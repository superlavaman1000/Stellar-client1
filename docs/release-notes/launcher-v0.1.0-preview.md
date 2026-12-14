**Preview build of the Stellar Launcher (Tauri) for Windows.** Download `Stellar-Launcher-Setup-0.1.0-preview.exe` below, run it, then open Stellar Launcher from the Start menu.

What works:
- The launcher opens in its own window with the Stellar home screen.
- Instances are stored in the launcher's own data folder (`%APPDATA%\dev.stellarclient.launcher`). Your `.minecraft` folder is never touched.

Not available yet (the app says so instead of pretending):
- Microsoft sign-in. It needs an Azure app registration approved by Mojang.
- Launching Minecraft.

Notes:
- The installer is not code-signed, so Windows SmartScreen may warn "Windows protected your PC". Click **More info**, then **Run anyway**.
- Installs for the current user only; no administrator rights needed. Uninstall from Windows Settings > Apps.
- This is separate from the Electron Stellar Launcher on `main`, and it does not affect that launcher's automatic updates.
