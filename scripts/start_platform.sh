#!/usr/bin/env bash
set -euo pipefail
service_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$service_root"
service_java="${JAVA_HOME:+$JAVA_HOME/bin/}java"
service_jar="${PLATFORM_APPLICATION_JAR:-target/agentscope-platform-java-0.1.0-SNAPSHOT.jar}"
exec "$service_java" -jar "$service_jar" "$@"
