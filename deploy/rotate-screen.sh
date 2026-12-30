#!/bin/bash
# Rotates picture and touch together. Run on the Pi:
#   sudo ./rotate-screen.sh left|right|inverted|normal
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run with sudo" >&2; exit 1; }
case "${1:-}" in
    left)     rotate=left;     matrix="0 -1 1 1 0 0 0 0 1" ;;
    right)    rotate=right;    matrix="0 1 0 -1 0 1 0 0 1" ;;
    inverted) rotate=inverted; matrix="-1 0 1 0 -1 1 0 0 1" ;;
    normal)   rotate=;         matrix="1 0 0 0 1 0 0 0 1" ;;
    *) echo "Usage: $0 left|right|inverted|normal" >&2; exit 1 ;;
esac

# picture: read by session.sh
touch /etc/default/steambath
sed -i '/^ROTATE=/d' /etc/default/steambath
echo "ROTATE=$rotate" >>/etc/default/steambath

# touch: read by the X server
mkdir -p /etc/X11/xorg.conf.d
cat >/etc/X11/xorg.conf.d/90-touch-rotation.conf <<X
Section "InputClass"
    Identifier "steambath touch rotation"
    MatchIsTouchscreen "on"
    Option "TransformationMatrix" "$matrix"
EndSection
X
sync
systemctl restart steambath.service
echo "Screen set to: $1. If it is upside down, use the opposite direction."
