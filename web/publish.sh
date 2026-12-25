#!/bin/sh
# Puts the web app on the gh-pages branch, stamped with a version so installed copies know to update.
set -e
cd "$(dirname "$0")/.."
git diff --quiet HEAD -- web || { echo "Commit the changes in web/ first."; exit 1; }
v=$(git rev-parse --short HEAD); d=$(mktemp -d)
git worktree prune; git fetch -q origin +gh-pages:refs/remotes/origin/gh-pages 2>/dev/null && git worktree add -q -B gh-pages "$d" origin/gh-pages || git worktree add -q --orphan -b gh-pages "$d"
find "$d" -mindepth 1 -maxdepth 1 ! -name .git -exec rm -rf {} +
cp -r web/. "$d"; rm -rf "$d/test" "$d/publish.sh" "$d/package.json"; touch "$d/.nojekyll"
sed -i.bak "s/const VERSION = 'dev'/const VERSION = '$v'/" "$d/sw.js"; rm "$d/sw.js.bak"
git -C "$d" add -A; git -C "$d" commit -q -m "Web app $v" || true; git -C "$d" push -q origin gh-pages
git worktree remove --force "$d"; echo "Published $v"
