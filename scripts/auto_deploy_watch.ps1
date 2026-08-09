# auto_deploy_watch.ps1
# Vigia por ate 90 min. Quando o Quest 3 for autorizado, instala e inicia o MineQuest.
# Escreve tudo em auto_deploy.log.
$adb    = "adb"
$apk    = ".\launcher-debug.apk"
$pkg    = "com.minequest.app"
$act    = "pojlib.UnityPlayerActivity"
$log    = ".\auto_deploy.log"
function Log($m){ $ts=Get-Date -Format "HH:mm:ss"; "$ts  $m" | Tee-Object -FilePath $log -Append | Out-Null }

"" | Set-Content $log
Log "Watcher iniciado. Aguardando o Quest 3..."
& $adb start-server | Out-Null

$serialLine = $null
for ($i=0; $i -lt 2700; $i++) {   # 2700 * 2s = 90 min
    $d = & $adb devices 2>&1 | Select-String "device$"
    if ($d) { $serialLine = $d[0].ToString().Split()[0]; break }
    Start-Sleep -Seconds 2
}
if (-not $serialLine) { Log "Timeout: nenhum dispositivo em 90 min. Rode deploy_minequest.ps1 manualmente."; exit 1 }

Log "Dispositivo detectado: $serialLine"
Log "Instalando MineQuest..."
$out = & $adb -s $serialLine install -r -g $apk 2>&1
Log ($out -join " ")
if ($out -match "INSTALL_FAILED_UPDATE_INCOMPATIBLE|signatures do not match|VERSION_DOWNGRADE") {
    Log "Conflito -> desinstalando e reinstalando..."
    & $adb -s $serialLine uninstall $pkg 2>&1 | Out-Null
    $out = & $adb -s $serialLine install -g $apk 2>&1
    Log ($out -join " ")
}
if (($out -join "`n") -notmatch "Success") { Log "Falha na instalacao."; exit 1 }
Log "Instalado. Concedendo permissoes e iniciando..."
& $adb -s $serialLine shell pm grant $pkg android.permission.READ_EXTERNAL_STORAGE 2>&1 | Out-Null
& $adb -s $serialLine shell pm grant $pkg android.permission.WRITE_EXTERNAL_STORAGE 2>&1 | Out-Null
& $adb -s $serialLine shell am start -n "$pkg/$act" 2>&1 | Out-Null
Log "MineQuest iniciado. Coloque o headset. Coletando log 45s..."
& $adb -s $serialLine logcat -c 2>&1 | Out-Null
Start-Sleep -Seconds 45
$lc = & $adb -s $serialLine logcat -d -v time 2>&1 | Select-String "pojlib|Unity|MineQuest|OpenXR|Fatal|AndroidRuntime|Recenter|menu"
($lc | Select-Object -Last 80) -join "`n" | Add-Content $log
Log "Concluido. Verifique o menu no VR."

