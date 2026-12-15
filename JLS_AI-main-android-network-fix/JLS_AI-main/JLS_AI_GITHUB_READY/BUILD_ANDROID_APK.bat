@echo off
setlocal
echo ===========================================
echo          JLS AI Android APK Builder
echo ===========================================
where node >nul 2>nul || (echo Install Node.js 20+ first.& pause& exit /b 1)
where java >nul 2>nul || (echo Install JDK 17 first.& pause& exit /b 1)
echo.
echo Installing packages...
call npm install || goto :error
echo.
echo Building web app...
call npm run build || goto :error
if not exist android (
  echo Adding Android platform...
  call npx cap add android || goto :error
)
echo Syncing Android project...
call npx cap sync android || goto :error
echo.
echo Android project ready. Open android\ in Android Studio.
echo In Android Studio select Build ^> Build Bundle(s) / APK(s) ^> Build APK(s).
echo APK output: android\app\build\outputs\apk\debug\app-debug.apk
pause
exit /b 0
:error
echo.
echo Build step failed. Check the error above.
pause
exit /b 1
