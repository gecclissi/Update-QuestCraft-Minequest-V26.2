# deploy_minequest.ps1
# Espera o Quest 3 reconectar, instala o MineQuest e o inicia.
# Uso: clique com o botao direito > "Executar com PowerShell", ou rode:
#   powershell -ExecutionPolicy Bypass -File deploy_minequest.ps1

$ErrorActionPreference = "Stop"
$adb    = "adb"
$apk    = ".\launcher-debug.apk"
$pkg    = "com.minequest.app"
$act    = "pojlib.UnityPlayerActivity"
$serial = "<YOUR_DEVICE_SERIAL>"

if (-not (Test-Path $apk)) { Write-Host "APK nao encontrado: $apk" -ForegroundColor Red; exit 1 }

Write-Host "== MineQuest deploy ==" -ForegroundColor Cyan
Write-Host ("APK: {0:N1} MB" -f ((Get-Item $apk).Length/1MB))

# 1) Garante o servidor adb e espera o dispositivo
& $adb start-server | Out-Null
Write-Host "Aguardando o Quest 3 (conecte o cabo USB e coloque o headset para autorizar)..." -ForegroundColor Yellow

$found = $false
for ($i = 0; $i -lt 120; $i++) {
    $devs = & $adb devices 2>&1 | Select-String "device$"
    if ($devs) { $found = $true; break }
    Start-Sleep -Seconds 2
}
if (-not $found) { Write-Host "Nenhum dispositivo autorizado apareceu em 4 min. Verifique o cabo e o popup de depuracao USB." -ForegroundColor Red; exit 1 }

$serialLine = (& $adb devices | Select-String "device$").ToString().Split()[0]
Write-Host ("Dispositivo detectado: {0}" -f $serialLine) -ForegroundColor Green

# 2) Instala (tenta -r; se assinatura conflitar, desinstala e reinstala)
Write-Host "Instalando..." -ForegroundColor Cyan
$out = & $adb -s $serialLine install -r -g $apk 2>&1
Write-Host $out
if ($out -match "INSTALL_FAILED_UPDATE_INCOMPATIBLE|signatures do not match|INSTALL_FAILED_VERSION_DOWNGRADE") {
    Write-Host "Conflito de assinatura/versao -> desinstalando versao antiga e reinstalando..." -ForegroundColor Yellow
    & $adb -s $serialLine uninstall $pkg 2>&1 | Out-Null
    $out = & $adb -s $serialLine install -g $apk 2>&1
    Write-Host $out
}
if (($out -join "`n") -notmatch "Success") { Write-Host "Falha na instalacao." -ForegroundColor Red; exit 1 }
Write-Host "Instalado com sucesso." -ForegroundColor Green

# 3) Concede permissoes de armazenamento (best-effort) e inicia
& $adb -s $serialLine shell pm grant $pkg android.permission.READ_EXTERNAL_STORAGE 2>&1 | Out-Null
& $adb -s $serialLine shell pm grant $pkg android.permission.WRITE_EXTERNAL_STORAGE 2>&1 | Out-Null

Write-Host "Iniciando MineQuest..." -ForegroundColor Cyan
& $adb -s $serialLine shell am start -n "$pkg/$act" 2>&1 | Write-Host

Write-Host "`nColoque o headset. Capturando log por 40s (Ctrl+C para parar)..." -ForegroundColor Yellow
& $adb -s $serialLine logcat -c 2>&1 | Out-Null
$job = Start-Job -ScriptBlock { param($adb,$serial) & $adb -s $serial logcat -v time } -ArgumentList $adb,$serialLine
Start-Sleep -Seconds 40
Receive-Job $job | Select-String "pojlib|Unity|MineQuest|OpenXR|Fatal|AndroidRuntime|menu|Recenter" | Select-Object -Last 60
Stop-Job $job -ErrorAction SilentlyContinue; Remove-Job $job -ErrorAction SilentlyContinue
Write-Host "`nPronto. Se o menu aparecer no VR, o MineQuest esta funcionando!" -ForegroundColor Green

