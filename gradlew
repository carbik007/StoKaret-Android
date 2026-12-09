#!/bin/sh
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
if [ -f "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" ]; then
  exec java -classpath "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain "$@"
fi
echo "gradle-wrapper.jar is missing. Open the project in Android Studio and regenerate the Gradle wrapper, or run: gradle wrapper --gradle-version 8.9" >&2
exit 1
