# Launcher backend contract (Tauri commands)

The UI calls these through `launcher/src/backend/tauri.ts`. They are the work for `launcher/src-tauri` (Rust),
which is not started yet. Rust (stable 1.100.1, MSVC toolchain) is installed on the dev machine.

| Command | Returns | Notes |
| --- | --- | --- |
| `get_account` | `Account \| null` | Reads the refresh token from Windows Credential Manager, refreshes silently |
| `sign_in` | `Account` | System-browser Microsoft OAuth (auth code + PKCE) -> Xbox Live -> XSTS -> Minecraft services; checks Java Edition entitlement. Never handles passwords |
| `list_instances` | `InstanceManifest[]` | `<data>/instances/*/stellar-instance.json` (schema in `shared/schemas`) |
| `create_instance` | `InstanceManifest` | `{ preset, name }`; isolated game dir; never touches `.minecraft` |
| `launch_instance` | `void` | Emits `launch://event` (`LaunchEvent`) and `launch://log` (`LogLine`); refuses if a launch is running |
| `cancel_launch` | `void` | Only before the game process starts; cleans partial downloads |
| `recent_servers` | `RecentServer[]` | From the instance's `servers.dat` plus Stellar's own history |
| `last_practice` | `PracticeSummary \| null` | Written by the mod over the private local channel |

Extra launch args the launcher passes to the mod: `-Dstellar.instance.name=<instance name>`.

## External dependency: Microsoft app registration

Signing in needs an Azure AD (Entra) app registration **approved by Mojang for the Minecraft services API**.
Until that exists, sign-in cannot work outside development, and the mod is tested only in the Fabric dev
environment (offline dev account), as the spec allows.
