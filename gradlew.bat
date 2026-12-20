@rem ClearRupee Gradle Wrapper launcher for Windows
@echo off
set APP_HOME=%~dp0
set WRAPPER_JAR=%APP_HOME%gradle\wrapper\gradle-wrapper.jar
if exist "%WRAPPER_JAR%" (
    java.exe -Xmx64m -Xms64m -Dorg.gradle.appname=gradlew -classpath "%WRAPPER_JAR%" org.gradle.wrapper.GradleWrapperMain %*
) else (
    where gradle >nul 2>nul
    if %ERRORLEVEL% EQU 0 (
        gradle %*
    ) else (
        echo Error: gradle-wrapper.jar not found and 'gradle' is not on PATH.
        echo Open this project in Android Studio or run 'gradle wrapper'.
        exit /b 1
    )
)
