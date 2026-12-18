; Stellar Launcher uninstaller additions (electron-builder "nsis.include").
; Uninstalling keeps instances, worlds, screenshots and settings in %APPDATA%\Stellar Launcher, but removes
; the saved Microsoft sign-in tokens. Not on updates: an auto-update runs the old uninstaller with
; --updated, and players must stay signed in through those.
; (This lives in assets/ because the repo's .gitignore ignores every build/ folder.)

!macro customUnInstall
  ${ifNot} ${isUpdated}
    ; Electron keeps app data per user, even for a per-machine install.
    ${if} $installMode == "all"
      SetShellVarContext current
    ${endif}
    Delete "$APPDATA\Stellar Launcher\accounts.dat"
    Delete "$APPDATA\Stellar Launcher\account.dat"
    ${if} $installMode == "all"
      SetShellVarContext all
    ${endif}
  ${endif}
!macroend
