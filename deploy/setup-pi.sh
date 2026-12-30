#!/bin/bash
# One-time preparation of the Pi. Run on the Pi:  sudo ./setup-pi.sh
# Safe to run again.
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run with sudo" >&2; exit 1; }
app_user=${SUDO_USER:?run through sudo from the user that will own the application}
here=$(cd "$(dirname "$0")" && pwd)

apt-get update
apt-get install -y --no-install-recommends \
    openjdk-25-jre xserver-xorg-core xserver-xorg-legacy xserver-xorg-input-libinput \
    xinit openbox x11-xserver-utils fonts-dejavu-core i2c-tools mpv

raspi-config nonint do_i2c 0
usermod -aG i2c,video,input,render,tty "$app_user"

# the X server is started by a service, not from a console login
cat >/etc/X11/Xwrapper.config <<'X'
allowed_users=anybody
needs_root_rights=yes
X

install -d -o "$app_user" -g "$app_user" /opt/steambath
[ -e /etc/default/steambath ] || cat >/etc/default/steambath <<'X'
# Screen rotation: left, right or inverted
ROTATE=
# Extra Java options, e.g. -Dsteambath.simulate=true to run without the Arduino
STEAMBATH_OPTS=
X
sed "s/@USER@/$app_user/" "$here/steambath.service" >/etc/systemd/system/steambath.service
systemctl daemon-reload
systemctl enable steambath.service
echo "Done. Deploy the application, then reboot."
