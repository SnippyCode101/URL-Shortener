#!/usr/bin/env bash
# Sets up the portable JDK 17 + Maven toolchain for this project.
# Usage: source ./env.sh
#
# This keeps the build fully self-contained (no system-wide installs).
# The .tools/ directory is gitignored; delete it to reclaim disk space.

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

export JAVA_HOME="$PROJECT_DIR/.tools/jdk-17.0.20+8"
export PATH="$JAVA_HOME/bin:$PROJECT_DIR/.tools/apache-maven-3.9.9/bin:$PATH"

echo "JAVA_HOME=$JAVA_HOME"
echo "Maven: $(mvn -version | head -1)"
echo "Java : $(java -version 2>&1 | head -1)"