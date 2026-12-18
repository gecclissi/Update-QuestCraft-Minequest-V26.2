package pojlib.install;

import android.app.Activity;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import org.apache.commons.io.FileUtils;

import pojlib.APIHandler;
import pojlib.util.download.DownloadManager;
import pojlib.util.download.DownloadUtils;
import pojlib.util.json.MinecraftInstances;
import pojlib.util.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Map;
import java.util.StringJoiner;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

//This class reads data from a game version json and downloads its contents.
//This works for the base game as well as mod loaders
public class Installer {

    public static void installJVM(Activity activity, boolean force) {
        installJVM(activity, force, "JRE");
    }

    // runtimeName is "JRE" (downloaded Java 22, default) or "JRE-25" (bundled Java 25 for MC 26.x).
    public static void installJVM(Activity activity, boolean force, String runtimeName) {
        Logger.getInstance().appendToLog("Checking JRE (" + runtimeName + ")");
        File jre = new File(activity.getFilesDir(), "runtimes/" + runtimeName);
        String jreURL = "https://github.com/QuestCraftPlusPlus/android-openjdk-build-multiarch/releases/latest/download/JRE.zip";

        try {
            if (isRuntimeComplete(jre) && !force) {
                Logger.getInstance().appendToLog("JRE already installed (" + runtimeName + ")");
                return;
            }

            Logger.getInstance().appendToLog("Installing " + runtimeName);
            File runtimesDir = new File(activity.getFilesDir(), "runtimes");
            File jreZip = new File(runtimesDir, runtimeName + ".zip");

            boolean installed = false;
            String lastError = null;
            // Extraction used to write straight into the final runtime dir with a tiny buffer.
            // The ~96MB "lib/modules" entry could be interrupted (ANR/kill), leaving a
            // half-populated dir that the old existence-only guard never repaired -> the JVM's
            // libjvm.so was missing and the game crashed on launch. Extract into a temp dir,
            // verify the JVM is actually there, then atomically swap it in. Retry a few times.
            for (int attempt = 1; attempt <= 3 && !installed; attempt++) {
                try {
                    if (!jreZip.exists() || jreZip.length() == 0) {
                        if (runtimeName.equals("JRE-25")) {
                            // Java 25 runtime is bundled inside the APK because MC 26.x Fabric mods require Java >= 25.
                            DownloadUtils.downloadFile("bundled:JRE-25.zip", jreZip);
                        } else {
                            DownloadUtils.downloadFile(jreURL, jreZip);
                        }
                        DownloadManager.reset();
                    }

                    File jreTmp = new File(runtimesDir, runtimeName + ".tmp");
                    deleteRecursively(jreTmp);
                    if (!jreTmp.mkdirs()) throw new IOException("Could not create temp dir " + jreTmp);
                    FileUtil.unzipArchive(jreZip.getPath(), jreTmp.getPath());

                    if (!isRuntimeComplete(jreTmp)) {
                        Logger.getInstance().appendToLog("JRE extraction incomplete (attempt " + attempt + "/3); retrying");
                        deleteRecursively(jreTmp);
                        jreZip.delete(); // re-download next attempt in case the archive was truncated
                        continue;
                    }

                    // libawt_xawt.so (X11 AWT) is optional on this headless/LWJGL setup and is not
                    // shipped in either runtime zip; copy it only if the APK actually provides one.
                    // A missing source must never abort the install (it previously did).
                    try {
                        File awt = new File(jreTmp, "lib/libawt_xawt.so");
                        File awtSrc = new File(activity.getApplicationInfo().nativeLibraryDir, "libawt_xawt.so");
                        if (!awt.exists() && awtSrc.exists()) {
                            Files.copy(awtSrc.toPath(), awt.toPath());
                        }
                    } catch (IOException awtEx) {
                        Logger.getInstance().appendToLog("Note: libawt_xawt.so not copied (" + awtEx.getMessage() + "); continuing");
                    }

                    if (jre.exists()) deleteRecursively(jre);
                    FileUtils.moveDirectory(jreTmp, jre);
                    installed = isRuntimeComplete(jre);
                } catch (IOException e) {
                    lastError = String.valueOf(e);
                    Logger.getInstance().appendToLog("JRE install attempt " + attempt + " failed: " + e);
                }
            }

            if (installed) {
                jreZip.delete();
                Logger.getInstance().appendToLog("JRE installed (" + runtimeName + ")");
            } else {
                Logger.getInstance().appendToLog("Failed to install JRE (" + runtimeName + ")"
                        + (lastError != null ? ": " + lastError : ""));
            }
        } catch (Throwable e) {
            Logger.getInstance().appendToLog("Failed to install JRE: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // A runtime is only usable if the launcher (bin/java) and the JVM shared library
    // (lib/server/libjvm.so) are both present. Checking real files instead of just the
    // directory means an interrupted extraction is detected and repaired, not skipped.
    private static boolean isRuntimeComplete(File jre) {
        return jre.isDirectory()
                && new File(jre, "bin/java").exists()
                && new File(jre, "lib/server/libjvm.so").exists();
    }

    private static void deleteRecursively(File f) {
        if (f == null || !f.exists()) return;
        try {
            if (f.isDirectory()) FileUtils.deleteDirectory(f);
            else f.delete();
        } catch (IOException ignored) {
            // best-effort cleanup
        }
    }

    // Will only download client if it is missing, however it will overwrite if sha1 does not match the downloaded client
    // Returns client classpath
    public static CompletableFuture<String> installClient(VersionInfo minecraftVersionInfo, String gameDir) throws IOException {
        return CompletableFuture.supplyAsync(() -> {
            Logger.getInstance().appendToLog("Checking Client");

            File clientFile = new File(gameDir + "/versions/" + minecraftVersionInfo.id + "/client.jar");

            try {
                for (int i = 0; i < 5; i++) {
                    if (i == 4)
                        throw new RuntimeException("Client download failed after 5 retries");

                    if (!clientFile.exists()) {
                        DownloadUtils.downloadFile(minecraftVersionInfo.downloads.client.url, clientFile);
                    } else if (DownloadUtils.compareSHA1(clientFile, minecraftVersionInfo.downloads.client.sha1)) {
                        clientFile.delete();
                        DownloadUtils.downloadFile(minecraftVersionInfo.downloads.client.url, clientFile);
                    }

                    // Check if the downloaded client matches the expected SHA1 hash
                    if (DownloadUtils.compareSHA1(clientFile, minecraftVersionInfo.downloads.client.sha1)) {
                        Logger.getInstance().appendToLog("Client downloaded");
                        return clientFile.getAbsolutePath();
                    }
                }
            } catch (IOException e) {
                Logger.getInstance().appendToLog("Failed to download client: " + e.getMessage());
                e.printStackTrace();
            }
            return null;
        });
    }

    // Will only download library if it is missing, however it will overwrite if sha1 does not match the downloaded library
    // Returns the classpath of the downloaded libraries
    public static CompletableFuture<String> installLibraries(VersionInfo versionInfo, String gameDir) throws IOException {
        return CompletableFuture.supplyAsync(() -> {
            Logger.getInstance().appendToLog("Checking Libraries for: " + versionInfo.id);
            StringJoiner classpath = new StringJoiner(File.pathSeparator);

            for (VersionInfo.Library library : versionInfo.libraries) {
                if (library.name.contains("lwjgl") || (library.name.contains("org.ow2.asm")) & !versionInfo.id.contains("fabric")) {
                    continue;
                }
                for (int i = 0; i < 5; i++) {
                    if (i == 4)
                        throw new RuntimeException(String.format("Library download of %s failed after 5 retries", library.name));

                    File libraryFile;
                    String sha1;

                    //Null means mod lib, otherwise vanilla lib
                    try {
                        if (library.downloads == null) {
                            String path = parseLibraryNameToPath(library.name);
                            libraryFile = new File(gameDir + "/libraries/", path);
                            sha1 = APIHandler.getRaw(library.url + path + ".sha1");
                            if (!libraryFile.exists()) {
                                Logger.getInstance().appendToLog("Downloading: " + library.name);
                                DownloadUtils.downloadFile(library.url + path, libraryFile);
                            }
                        } else {
                            VersionInfo.Library.Artifact artifact = library.downloads.artifact;
                            libraryFile = new File(gameDir + "/libraries/", artifact.path);
                            sha1 = artifact.sha1;
                            if (!libraryFile.exists()) {
                                Logger.getInstance().appendToLog("Downloading: " + library.name);
                                DownloadUtils.downloadFile(artifact.url, libraryFile, artifact.size);
                            }
                        }
                        if (DownloadUtils.compareSHA1(libraryFile, sha1)) {
                            classpath.add(libraryFile.getAbsolutePath());
                            break;
                        }
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
            }

            // Add our GLFW
            classpath.add(Constants.USER_HOME + "/lwjgl3/lwjgl-glfw-classes.jar");
            // MineQuest: Minecraft 26.3+ uses SDL3 (org.lwjgl.sdl) instead of GLFW. The SDL3 bridge
            // (sdl3-bridge/ in the MineQuest repo) implements the SDL3 calls on top of our GLFW.
            // It only adds org.lwjgl.sdl classes, so older versions never load it. Refreshed from the
            // APK on every launch so an app update replaces an old copy.
            File sdlBridge = new File(Constants.USER_HOME + "/lwjgl3/sdl3-bridge.jar");
            try {
                DownloadUtils.downloadFile("bundled:pojlib/sdl3-bridge.jar", sdlBridge);
                classpath.add(sdlBridge.getAbsolutePath());
            } catch (IOException e) {
                Logger.getInstance().appendToLog("SDL3 bridge not available (MC 26.3+ will not start): " + e);
            }
            // DNS SRV Resolver fix
            classpath.add(Constants.USER_HOME + "/hacks/ResConfHack.jar");

            Logger.getInstance().appendToLog("Libraries installed");
            return classpath.toString();
        });
    }

    //Only works on minecraft, not fabric, quilt, etc...
    //Will only download asset if it is missing
    public static CompletableFuture<String> installAssets(VersionInfo minecraftVersionInfo, String gameDir) throws IOException {
        return CompletableFuture.supplyAsync(() -> {
            Logger.getInstance().appendToLog("Checking assets");
            JsonObject assets = APIHandler.getFullUrl(minecraftVersionInfo.assetIndex.url, JsonObject.class);

            for (Map.Entry<String, JsonElement> entry : assets.getAsJsonObject("objects").entrySet()) {
                VersionInfo.Asset asset = new Gson().fromJson(entry.getValue(), VersionInfo.Asset.class);
                DownloadManager.addTotalBytes(asset.size);
            }

            ThreadPoolExecutor tp = new ThreadPoolExecutor(8, 8, 100, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>());

            for (Map.Entry<String, JsonElement> entry : assets.getAsJsonObject("objects").entrySet()) {
                AsyncDownload thread = new AsyncDownload(entry, gameDir);
                tp.execute(thread);
            }

            tp.shutdown();
            try {
                while (!tp.awaitTermination(100, TimeUnit.MILLISECONDS)) ;
            } catch (InterruptedException e) {
                Logger.getInstance().appendToLog("Download thread interrupted" + e.getMessage());
            }

            File indexJson = new File(gameDir + "/assets/indexes/" + minecraftVersionInfo.assets + ".json");
            if (!indexJson.exists()) {
                try {
                    DownloadUtils.downloadFile(minecraftVersionInfo.assetIndex.url, indexJson);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }

            return new File(gameDir + "/assets").getAbsolutePath();
        });
    }

    public static void moveLocalAssets(Activity activity, MinecraftInstances.Instance instance) throws IOException {
        try {
            FileUtils.writeByteArrayToFile(new File(instance.gameDir + "/config/sodium-options.json"), FileUtil.loadFromAssetToByte(activity, "sodium-options.json"));
            FileUtils.writeByteArrayToFile(new File(instance.gameDir + "/config/smoothboot.json"), FileUtil.loadFromAssetToByte(activity, "smoothboot.json"));
            FileUtils.writeByteArrayToFile(new File(instance.gameDir + "/config/immediatelyfast.json"), FileUtil.loadFromAssetToByte(activity, "immediatelyfast.json"));
            FileUtils.writeByteArrayToFile(new File(instance.gameDir + "/config/moreculling.toml"), FileUtil.loadFromAssetToByte(activity,"moreculling.toml"));
            FileUtils.writeByteArrayToFile(new File(instance.gameDir + "/config/modernfix-mixins.properties"), FileUtil.loadFromAssetToByte(activity,"modernfix-mixins.properties"));
            FileUtils.writeByteArrayToFile(new File(instance.gameDir + "/options.txt"), FileUtil.loadFromAssetToByte(activity, "options.txt"));
            FileUtils.writeByteArrayToFile(new File(instance.gameDir + "/servers.dat"), FileUtil.loadFromAssetToByte(activity, "servers.dat"));
            FileUtils.writeByteArrayToFile(new File(instance.gameDir + "/config/vivecraft-client-config.json"), FileUtil.loadFromAssetToByte(activity, "vivecraft-client-config.json"));
            FileUtils.writeByteArrayToFile(new File(Constants.USER_HOME + "/hacks/ResConfHack.jar"), FileUtil.loadFromAssetToByte(activity, "hacks/ResConfHack.jar"));
            FileUtils.writeByteArrayToFile(new File(Constants.USER_HOME + "/hacks/resolv.conf"), FileUtil.loadFromAssetToByte(activity, "hacks/resolv.conf"));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static class AsyncDownload implements Runnable {
        private final Map.Entry<String, JsonElement> entry;
        private final String gameDir;
        private final String fileName;

        public AsyncDownload(Map.Entry<String, JsonElement> entry, String gameDir) {
            this.entry = entry;
            this.gameDir = gameDir;
            this.fileName = entry.getKey();
        }

        @Override
        public void run() {
            VersionInfo.Asset asset = new Gson().fromJson(entry.getValue(), VersionInfo.Asset.class);
            String path = asset.hash.substring(0, 2) + "/" + asset.hash;
            File assetFile = new File(gameDir + "/assets/objects/", path);

            for (int i = 0; i < 5; i++) {
                if (i == 4) throw new RuntimeException(String.format("Asset download of %s failed after 5 retries", fileName));

                if (!assetFile.exists()) {
                    Logger.getInstance().appendToLog("Downloading: " + fileName);
                    try {
                        DownloadUtils.downloadFile(Constants.MOJANG_RESOURCES_URL + "/" + path, assetFile, 0);
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                }

                if (DownloadUtils.compareSHA1(assetFile, asset.hash)) {
                    break;
                } else {
                    assetFile.delete();
                }
            }
        }
    }


    //Used for mod libraries, vanilla is handled a different (tbh better) way
    private static String parseLibraryNameToPath(String libraryName) {
        String[] parts = libraryName.split(":");
        String location = parts[0].replace(".", "/");
        String name = parts[1];
        String version = parts[2];

        return String.format("%s/%s/%s/%s", location, name, version, name + "-" + version + ".jar");
    }
}
