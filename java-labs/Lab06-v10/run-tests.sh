#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")"
root=$PWD
junit="$root/lib/junit-platform-console-standalone-1.12.2.jar"
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
failed=0
case "${1:-all}" in
  1|2) stages=("$1") ;;
  all) stages=(1 2) ;;
  *) echo "bash run-tests.sh [1|2|all]"; exit 2 ;;
esac
for i in "${stages[@]}"; do
  stage="Lab6_Stage$i"
  echo "===== $stage ====="
  out="$tmp/$i/classes"
  mkdir -p "$out" "$tmp/$i/tests"
  main=$(find "$stage/src" -name Main.java -print -quit)
  pkg=$(sed -nE 's/^[[:space:]]*package[[:space:]]+([a-zA-Z0-9_.]+)[[:space:]]*;.*/\1/p' "$main" | head -1)
  if [[ -z "$pkg" ]]; then echo "Не найден пакет Main.java" >&2; exit 1; fi
  # В старой версии на GitHub оба этапа объявляют package archive.
  # Подстраиваем только временные копии тестов под пакет студента.
  for f in "$stage"/test/*/*Test.java; do
    sed -E "s/^package [a-zA-Z0-9_.]+;/package $pkg;/" "$f" > "$tmp/$i/tests/$(basename "$f")"
  done
  javac -encoding UTF-8 -cp "$junit" -d "$out" "$(dirname "$main")"/*.java "$tmp/$i/tests"/*.java
  java -jar "$junit" execute --disable-banner --disable-ansi-colors \
      --class-path "$out" --class-path "$root/$stage/resources" --scan-class-path \
      --fail-if-no-tests --details=tree || failed=1
done
exit "$failed"
