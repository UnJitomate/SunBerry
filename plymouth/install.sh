#!/bin/sh
# Install the Plymouth theme (boot + shutdown) on the tablet. Run as root on the tablet
# from a copy of this folder (with frames-dark/ and frames-light/).
# Backs up both current theme directories first; restore with:
#   cp -a /root/plymouth-backup-<stamp>/tomato* /usr/share/plymouth/themes/
# No initramfs or kernel change: Plymouth starts from the root file system.
set -eu
HERE=$(cd "$(dirname "$0")" && pwd)
T=/usr/share/plymouth/themes
B=/root/plymouth-backup-$(date +%Y%m%d-%H%M%S)

# Frame counts must match SHUTDOWN_FRAMES / BOOT_FRAMES in the scripts.
check () {    # dir boot-count shutdown-count
    b=$(ls "$HERE/$1" | grep -c '^frame-[0-9]*\.png$' || true)
    s=$(ls "$HERE/$1" | grep -c '^shutdown-[0-9]*\.png$' || true)
    [ "$b" -eq "$2" ] && [ "$s" -eq "$3" ] || {
        echo "$1: got $b boot and $s shutdown frames, want $2 and $3" >&2; exit 1; }
}
check frames-light 132 90
check frames-dark 132 89

mkdir -p "$B"
cp -a "$T/tomato" "$T/tomato-dark" "$B/"
echo "backup: $B"

install_theme () {    # name frames-dir
    rm -f "$T/$1"/frame-*.png "$T/$1"/shutdown-*.png
    cp "$HERE/$2"/frame-*.png "$HERE/$2"/shutdown-*.png "$T/$1/"
    install -m 0644 "$HERE/$1.script" "$HERE/$1.plymouth" "$T/$1/"
    echo "installed $1: $(ls "$T/$1" | grep -c '^frame-') boot, $(ls "$T/$1" | grep -c '^shutdown-') shutdown frames"
}
install_theme tomato frames-light
install_theme tomato-dark frames-dark

# Shutdown needs the poweroff/reboot/halt splash units. They are static here and
# pulled in by poweroff.target, so only report their state.
for u in plymouth-poweroff plymouth-reboot plymouth-halt; do
    echo "$u: $(systemctl is-enabled "$u.service" 2>/dev/null || true) / $(systemctl is-active "$u.service" 2>/dev/null || true)"
done
echo "default theme: $(plymouth-set-default-theme)"
