using System.Collections;
using System.Globalization;
using System.IO;
using UnityEngine;

// MineQuest fix for the mispositioned / "black field" login menu on Quest.
//
// The authored MainMenu (World-Space canvas) sits far ahead and high above the
// XR rig's starting eye pose, so on the headset it lands off-view and the user
// only sees an empty dark panel ("campo preto") where the menu should be. There
// is no runtime recenter in the original scene, so it never comes into view.
//
// This component runs automatically after the scene loads (no scene wiring
// required). By default it uses mode="authored": it leaves the menu exactly
// where QuestCraft authored it (fixed in the room) and only normalises its size,
// so it appears at the same spot/size as the original QuestCraft launcher.
//
// An optional mode="front" is also available (via the config file below): it
// instead anchors the menu a set distance in front of the user. In front mode
// the panel is WORLD-LOCKED by default (anchored once at launch, then it stays
// put so the user can look around without it chasing the head); follow=1 makes
// it track the head continuously.
//
// All placement numbers can be overridden at runtime by a small text file on the
// headset so the layout can be fine-tuned WITHOUT rebuilding the APK:
//   /sdcard/Android/data/com.minequest.app/files/minequest_menu.cfg
// Keys (one per line, key=value, '#' starts a comment):
//   mode     = authored  # 'authored' = leave it where QuestCraft puts it (fixed);
//                        # 'front' = place it in front of the user instead
//   distance = 3.2   # (front mode) metres in front of the user
//   height   = 0.7   # (front mode) metres above eye level (can be negative)
//   size     = 1.0   # size multiplier (1 = QuestCraft's authored size)
//   yaw      = 0     # (front mode) horizontal offset in degrees (+ = to the right)
//   follow   = 0     # (front mode) 0 = world-locked (stays fixed); 1 = follow head
//   recenter = 0     # bump this number to re-apply placement now
//   always   = 0     # legacy alias for follow (kept for old configs)
// The file is polled once a second; editing and saving it re-applies live.
public static class MineQuestMenuFix
{
    [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
    private static void Bootstrap()
    {
#if UNITY_ANDROID && !UNITY_EDITOR
        var host = new GameObject("MineQuestMenuFix");
        Object.DontDestroyOnLoad(host);
        host.hideFlags = HideFlags.HideAndDontSave;
        host.AddComponent<MineQuestMenuFixDriver>();
#endif
    }
}

public class MineQuestMenuFixDriver : MonoBehaviour
{
    private const string MenuName = "MainMenu";
    private const float TimeoutSeconds = 10f;

    // Placement mode:
    //   "authored" (default) = leave the menu exactly where QuestCraft authored it
    //                          (fixed in the room), only normalising scale by 'size'.
    //   "front"              = (re)place it a set distance in front of the user.
    private string _mode = "authored";

    // Front-mode tuning. Overridable at runtime via minequest_menu.cfg.
    private float _distance = 3.2f;   // metres ahead
    private float _height = 0.7f;     // metres above eye level
    private float _size = 1.0f;       // scale multiplier (1 = QuestCraft's size)
    private float _yaw = 0f;          // horizontal degrees
    private bool _follow = false;     // false = world-locked (stays fixed)

    // Tracks the menu instance we last anchored so we re-anchor if it is recreated.
    private GameObject _lastMenu;

    // Captured ONCE from the authored layout so repeated re-applies never compound.
    // Defaults are the values read from the scene (Assets/Scenes/Main.unity) so the
    // menu can be restored even before a live capture succeeds.
    private bool _captured;
    private Vector3 _authoredPos = new Vector3(3.417f, 2.908f, -0.002f);
    private Quaternion _authoredRot = new Quaternion(0f, -0.7071068f, 0f, 0.7071068f);
    private Vector3 _authoredScale = new Vector3(0.00666f, 0.00666f, 0.00666f);
    private float _authoredDistance = 5.6f;

    private string _cfgPath;
    private System.DateTime _cfgStamp;

    private IEnumerator Start()
    {
        _cfgPath = Path.Combine(Application.persistentDataPath, "minequest_menu.cfg");

        Camera cam = null;
        float elapsed = 0f;
        while (elapsed < TimeoutSeconds)
        {
            cam = ResolveCamera();
            if (cam != null)
            {
                var t = cam.transform;
                bool tracking = t.position.sqrMagnitude > 0.0004f ||
                                Quaternion.Angle(t.rotation, Quaternion.identity) > 0.5f;
                if (tracking)
                    break;
            }
            elapsed += Time.unscaledDeltaTime;
            yield return null;
        }

        yield return new WaitForSeconds(0.75f);

        LoadConfig();

        var menu = GameObject.Find(MenuName);
        if (menu != null)
        {
            CaptureAuthored(menu.transform);
            cam = ResolveCamera();
            if (cam != null)
            {
                ApplyPlacement(menu.transform, cam.transform);
                _lastMenu = menu;
            }
        }

        // Keep watching: re-find the menu if it (re)appears after a restart, and
        // re-apply on config edits. In "authored" mode we never chase the head;
        // in "front" mode with follow=0 we place once and stay world-locked.
        while (true)
        {
            yield return new WaitForSeconds(1.0f);

            bool cfgChanged = LoadConfig();
            var m = GameObject.Find(MenuName);
            if (m == null)
                continue;

            CaptureAuthored(m.transform);
            var c = ResolveCamera();
            if (c == null)
                continue;

            bool newInstance = m != _lastMenu;
            bool followHead = _follow && _mode != "authored";
            if (followHead || newInstance || cfgChanged)
            {
                ApplyPlacement(m.transform, c.transform);
                _lastMenu = m;
            }
        }
    }

    // Dispatches to the configured placement mode.
    private void ApplyPlacement(Transform menu, Transform cam)
    {
        if (_mode == "authored")
            ApplyAuthored(menu);
        else
            PlaceInFront(menu, cam);
    }

    // Restore the menu to exactly where QuestCraft authored it (fixed in the room),
    // applying only the optional size multiplier.
    private void ApplyAuthored(Transform menu)
    {
        menu.position = _authoredPos;
        menu.rotation = _authoredRot;
        menu.localScale = _authoredScale * _size;
    }

    private void CaptureAuthored(Transform menu)
    {
        if (_captured)
            return;
        _authoredPos = menu.position;
        _authoredRot = menu.rotation;
        _authoredScale = menu.localScale;
        var cam = ResolveCamera();
        if (cam != null)
        {
            float d = Vector3.Distance(cam.transform.position, menu.position);
            if (d > 0.5f)
                _authoredDistance = d;
        }
        _captured = true;
    }

    // Returns true if the config file changed since last read.
    private bool LoadConfig()
    {
        try
        {
            if (!File.Exists(_cfgPath))
                return false;
            var stamp = File.GetLastWriteTimeUtc(_cfgPath);
            if (stamp == _cfgStamp)
                return false;
            _cfgStamp = stamp;

            foreach (var raw in File.ReadAllLines(_cfgPath))
            {
                var line = raw.Trim();
                if (line.Length == 0 || line[0] == '#')
                    continue;
                int eq = line.IndexOf('=');
                if (eq <= 0)
                    continue;
                var key = line.Substring(0, eq).Trim().ToLowerInvariant();
                var val = line.Substring(eq + 1).Trim();
                float f;
                bool haveF = float.TryParse(val, NumberStyles.Float, CultureInfo.InvariantCulture, out f);
                switch (key)
                {
                    case "mode":     _mode = val.ToLowerInvariant(); break;
                    case "distance": if (haveF) _distance = f; break;
                    case "height":   if (haveF) _height = f; break;
                    case "size":     if (haveF) _size = f; break;
                    case "yaw":      if (haveF) _yaw = f; break;
                    case "follow":   _follow = val == "1" || val.ToLowerInvariant() == "true"; break;
                    // 'recenter' needs no stored value: any file edit changes the
                    // file timestamp, which triggers a re-anchor via cfgChanged.
                    case "recenter": break;
                    // Legacy alias: old "always=1" meant continuous follow.
                    case "always":   _follow = val == "1" || val.ToLowerInvariant() == "true"; break;
                }
            }
            return true;
        }
        catch
        {
            return false;
        }
    }

    private static Camera ResolveCamera()
    {
        var cam = Camera.main;
        if (cam != null)
            return cam;
        foreach (var c in Camera.allCameras)
        {
            if (c != null && c.enabled && c.isActiveAndEnabled)
                return c;
        }
        return null;
    }

    private void PlaceInFront(Transform menu, Transform cam)
    {
        // Flatten camera forward so the panel stays level (ignore pitch/roll),
        // then apply the optional horizontal yaw offset.
        Vector3 forward = cam.forward;
        forward.y = 0f;
        if (forward.sqrMagnitude < 1e-4f)
            forward = Vector3.forward;
        forward.Normalize();
        if (Mathf.Abs(_yaw) > 0.01f)
            forward = Quaternion.AngleAxis(_yaw, Vector3.up) * forward;

        // Position: ahead of the user, pushed up by 'height' above eye level.
        Vector3 pos = cam.position + forward * _distance;
        pos.y = cam.position.y + _height;
        menu.position = pos;

        // Face the user.
        Vector3 toCam = cam.position - menu.position;
        toCam.y = 0f;
        if (toCam.sqrMagnitude < 1e-4f)
            toCam = -forward;
        menu.rotation = Quaternion.LookRotation(toCam.normalized, Vector3.up);

        // Scale: keep the authored apparent size (normalise to the authored
        // viewing distance) then apply the user's 'size' multiplier so the menu
        // can be grown to fill the black field.
        float baseFactor = _authoredDistance > 0.5f ? _distance / _authoredDistance : 1f;
        menu.localScale = _authoredScale * baseFactor * _size;
    }
}
