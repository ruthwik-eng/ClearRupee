#!/bin/sh
# Minimal Gradle Wrapper launcher; Android Studio or local Gradle 8.11.1+ builds directly.
# If gradle-wrapper.jar is absent, run `gradle wrapper` once or open directly in Android Studio.
APP_HOME=$(cd "$(dirname "$0")" && pwd)
WRAPPER_JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"
if [ -f "$WRAPPER_JAR" ]; then
    exec "${JAVA_HOME:+$JAVA_HOME/bin/}java" -Xmx64m -Xms64m -Dorg.gradle.appname=gradlew -classpath "$WRAPPER_JAR" org.gradle.wrapper.GradleWrapperMain "$@"
elif command -v gradle >/dev/null 2>&1; then
    exec gradle "$@"
else
    echo "Error: gradle-wrapper.jar not found and 'gradle' is not on PATH." >&2
    echo "Open this project in Android Studio (which provisions Gradle automatically) or run 'gradle wrapper'." >&2
    exit 1
fi
