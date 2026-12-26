@echo off
cd /d "%~dp0"
where node >nul 2>nul || (echo Install Node.js 24 first. & pause & exit /b 1)
if not exist node_modules\discord.js\package.json (
 call npm.cmd ci --ignore-scripts
 if errorlevel 1 goto done
)
if not exist .env copy /-Y .env.example .env >nul
findstr /R "^DISCORD_TOKEN=..*" .env >nul
if errorlevel 1 (
 echo Fill in your bot token and server ID locally, save, then close Notepad.
 start /wait notepad.exe .env
)
node index.js
:done
pause
