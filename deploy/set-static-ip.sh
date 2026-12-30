#!/bin/bash
# Gives the Pi a fixed address on its active connection. Run on the Pi:
#   sudo ./set-static-ip.sh [address]      default 192.168.200.105
# If the router cannot be reached with the new address, DHCP is restored.
set -euo pipefail
[ "$(id -u)" = 0 ] || { echo "Run with sudo" >&2; exit 1; }
ip=${1:-192.168.200.105}

read -r gw dev < <(ip -4 route show default | awk '{print $3, $5; exit}')
prefix=$(ip -4 -o addr show dev "$dev" | awk '{split($4, a, "/"); print a[2]; exit}')
con=$(nmcli -g GENERAL.CON-UUID device show "$dev")
[ -n "$gw" ] && [ -n "$prefix" ] && [ -n "$con" ] || { echo "No active connection found" >&2; exit 1; }

if ip -4 -o addr show dev "$dev" | grep -qF " $ip/"; then
    echo "$dev already uses $ip"
elif ! arping -D -q -c 3 -I "$dev" "$ip"; then
    echo "$ip is already used by another device, nothing changed" >&2
    exit 1
fi

# Applied in the background: changing the address drops the SSH session running this
systemd-run --quiet --collect --unit=steambath-static-ip /bin/bash -c '
    con=$1 ip=$2 prefix=$3 gw=$4
    sleep 2
    nmcli connection modify "$con" ipv4.method manual ipv4.addresses "$ip/$prefix" ipv4.gateway "$gw" ipv4.dns "$gw"
    if nmcli --wait 40 connection up "$con"; then
        for i in 1 2 3 4 5 6 7 8 9 10; do
            ping -c 1 -W 2 "$gw" && { echo "static address $ip active"; exit 0; }
            sleep 1
        done
    fi
    echo "router unreachable, back to DHCP"
    nmcli connection modify "$con" ipv4.method auto ipv4.addresses "" ipv4.gateway "" ipv4.dns ""
    nmcli --wait 60 connection up "$con"
' _ "$con" "$ip" "$prefix" "$gw"
echo "Switching $dev to $ip/$prefix (router $gw). Reconnect in about 15 seconds: ssh $SUDO_USER@$ip"
