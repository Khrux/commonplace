#!/bin/sh
# usage: preview.sh <survey.bin> <out.png> <px per block> <centre x> <centre z> <width> <height>
set -e
here=$(cd "$(dirname "$0")" && pwd)
root="$here/../.."
java_home=/var/home/khrux/.var/app/org.prismlauncher.PrismLauncher/data/PrismLauncher/java/java-runtime-epsilon
classes=$(mktemp -d)
"$java_home/bin/javac" -d "$classes" "$root/src/main/java/com/khrux/commonplace/world/level/atlas/MapColumn.java" "$root/src/client/java/com/khrux/commonplace/client/atlas/InkMap.java" "$here/Preview.java"
"$java_home/bin/java" -Xmx1g -Dcolors="$here/map_colors.txt" -cp "$classes" Preview "$@"
rm -rf "$classes"
