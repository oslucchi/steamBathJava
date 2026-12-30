#!/bin/sh
# Runs inside the X session started by steambath.service.
cd "$(dirname "$0")" || exit 1
mkdir -p log
# without it Java cannot open music files with accented names
export LC_CTYPE=C.UTF-8
xset s off -dpms s noblank
# e.g. ROTATE=left|right|inverted, set in /etc/default/steambath
if [ -n "$ROTATE" ]; then
    out=$(xrandr | awk '/ connected/{print $1; exit}')
    [ -n "$out" ] && xrandr --output "$out" --rotate "$ROTATE"
fi
openbox &

# Restart after a crash or a deploy; a normal exit from the application ends the session.
until java -Xmx256m $STEAMBATH_OPTS -jar steamBathJava.jar; do
    echo "steambath stopped, restarting in 3s" >&2
    sleep 3
done
