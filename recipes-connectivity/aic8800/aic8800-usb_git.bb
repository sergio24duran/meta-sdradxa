SUMMARY = "AIC8800D80 USB Wi-Fi 6 / Bluetooth 5.4 driver and firmware"
DESCRIPTION = "Out-of-tree driver for the Dragon Q6A's onboard Quectel FCU760K \
module (AICSemi AIC8800D80) on port 4 of the onboard USB 2.0 hub (upstream \
DTS: usba69c,8d80). The QCS6490's integrated WCN6750 (ath11k + WPSS) is not \
used on this board: the DTS deletes remoteproc_wpss and the wifi node. Built \
the way Radxa's aic8800-usb-dkms package builds it: Radxa's quilt series \
applied to the vendor source, then aic_load_fw (binds a69c:8d80 and uploads \
the firmware; the chip re-enumerates as a69c:8d81), aic8800_fdrv (Wi-Fi, \
cfg80211 FullMAC) and aic_btusb (Bluetooth HCI for BlueZ)."
HOMEPAGE = "https://github.com/radxa-pkg/aic8800"

# debian/copyright: src/* (vendor driver and firmware) GPL-2, Radxa's
# packaging GPL-3+. The firmware binaries ship without source.
LICENSE = "GPL-2.0-only & GPL-3.0-or-later"
LIC_FILES_CHKSUM = " \
    file://LICENSE;md5=1ebbd3e34237af26da5dc08a4e440464 \
    file://debian/copyright;md5=ccd22839cbff32b2bbe9a6ec05d11739 \
"

# Bump together with the kernel: Radxa adds one fix-linux-X.Y-build.patch
# per kernel release, gated on LINUX_VERSION_CODE. Recheck LIC_FILES_CHKSUM.
SRC_URI = " \
    git://github.com/radxa-pkg/aic8800.git;protocol=https;branch=main \
    file://0001-aic8800_fdrv-log-mgmt-tx-status-with-pr_debug.patch;apply=no \
"
SRCREV = "5a7b23b5e0b4f984718dedfa92bb4d85fa94be73"
PV = "5.0+git"

S = "${WORKDIR}/git"

inherit module

# Radxa keeps its fixes (newer kernels, the /lib/firmware/aic8800_fw/USB
# path, BlueZ instead of Bluedroid for aic_btusb) as a quilt series in
# debian/patches. Some vendor files are CRLF and the patches are not, so
# both are normalised to LF first. --fuzz=0 matches dpkg-source. Our own
# patches go on top of Radxa's series, so they are applied here too.
do_patch:append() {
    bb.build.exec_func('aic8800_apply_radxa_series', d)
}

aic8800_apply_radxa_series() {
    cd ${S}
    find src -type f \( -name '*.c' -o -name '*.h' -o -name Makefile \
        -o -name Kconfig -o -name '*.mk' \) -exec sed -i 's/\r$//' {} +
    while read -r p; do
        [ -n "$p" ] || continue
        sed 's/\r$//' debian/patches/$p | \
            patch -p1 --forward --fuzz=0 --no-backup-if-mismatch
    done < debian/patches/series
    patch -p1 --forward --fuzz=0 --no-backup-if-mismatch \
        < ${WORKDIR}/0001-aic8800_fdrv-log-mgmt-tx-status-with-pr_debug.patch
}

AIC8800_USB_DRIVERS = "${S}/src/USB/driver_fw/drivers"

# The driver opens /lib/firmware/aic8800_fw/USB/<chip>/<file> with
# filp_open(), not request_firmware(), so the layout must match exactly.
# The Dragon Q6A only needs the D80 directory (2.1 MB of the ~7 MB).
AIC8800_FW_DIRS ?= "aic8800D80"

do_compile() {
    unset CFLAGS CPPFLAGS CXXFLAGS LDFLAGS
    for dir in aic8800 aic_btusb; do
        oe_runmake -C ${STAGING_KERNEL_DIR} \
            M=${AIC8800_USB_DRIVERS}/$dir \
            O=${STAGING_KERNEL_BUILDDIR} \
            ARCH=${ARCH} CROSS_COMPILE=${TARGET_PREFIX} \
            CC="${KERNEL_CC}" LD="${KERNEL_LD}" AR="${KERNEL_AR}" \
            OBJCOPY="${KERNEL_OBJCOPY}" STRIP="${KERNEL_STRIP}" \
            modules
    done
}

do_install() {
    moddir=${D}${nonarch_base_libdir}/modules/${KERNEL_VERSION}/updates
    install -d $moddir
    install -m 0644 ${AIC8800_USB_DRIVERS}/aic8800/aic_load_fw/aic_load_fw.ko $moddir/
    install -m 0644 ${AIC8800_USB_DRIVERS}/aic8800/aic8800_fdrv/aic8800_fdrv.ko $moddir/
    install -m 0644 ${AIC8800_USB_DRIVERS}/aic_btusb/aic_btusb.ko $moddir/

    fwdir=${D}${nonarch_base_libdir}/firmware/aic8800_fw/USB
    install -d $fwdir
    for fw in ${AIC8800_FW_DIRS}; do
        cp -r --no-preserve=ownership ${S}/src/USB/driver_fw/fw/$fw $fwdir/
    done
}

# The Bluetooth interface (class e0/01/01) also matches mainline btusb, and
# the driver registered first when the chip re-enumerates as 8d81 binds it.
# Loading aic_btusb at boot, as Radxa does, makes it win.
KERNEL_MODULE_AUTOLOAD += "aic_load_fw aic8800_fdrv aic_btusb"

FILES:${PN} += "${nonarch_base_libdir}/firmware/aic8800_fw"
