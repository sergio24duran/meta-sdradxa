SUMMARY = "Restore the last known wall time in the initramfs"
DESCRIPTION = "initramfs-framework module: reads the time bpk-clock saved on \
the SD data partition and sets the clock forward to it before switch_root, \
so a board without RTC does not start every boot at the same 2025 clock \
(yocto-bpk#88)."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = "file://bpkclock"

inherit allarch

# 91: after 90-rootfs, before 92-overlayroot switches root.
do_install() {
    install -d ${D}/init.d
    install -m 0755 ${WORKDIR}/bpkclock ${D}/init.d/91-bpkclock
}

FILES:${PN} = "/init.d/91-bpkclock"
RDEPENDS:${PN} = "initramfs-framework-base"
