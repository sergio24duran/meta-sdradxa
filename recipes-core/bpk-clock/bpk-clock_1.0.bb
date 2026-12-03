SUMMARY = "Keep the last known wall time across boots on a board without RTC"
DESCRIPTION = "Saves the clock to the SD data partition every 10 minutes and \
at shutdown; the initramfs module sdradxa-initramfs-bpkclock restores it at \
the next boot (yocto-bpk#88). GPS (bpk-mavlink) or NTP still correct it later."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = " \
    file://bpk-clock-save \
    file://bpk-clock-save.service \
    file://bpk-clock-save.timer \
    file://bpk-clock-shutdown.service \
"

S = "${WORKDIR}"

inherit allarch systemd

SYSTEMD_SERVICE:${PN} = "bpk-clock-save.timer bpk-clock-shutdown.service"
SYSTEMD_AUTO_ENABLE = "enable"

do_install() {
    install -d ${D}${bindir}
    install -m 0755 ${S}/bpk-clock-save ${D}${bindir}/bpk-clock-save
    install -d ${D}${systemd_system_unitdir}
    install -m 0644 ${S}/bpk-clock-save.service ${D}${systemd_system_unitdir}/
    install -m 0644 ${S}/bpk-clock-save.timer ${D}${systemd_system_unitdir}/
    install -m 0644 ${S}/bpk-clock-shutdown.service ${D}${systemd_system_unitdir}/
}

FILES:${PN} = " \
    ${bindir}/bpk-clock-save \
    ${systemd_system_unitdir}/bpk-clock-save.service \
    ${systemd_system_unitdir}/bpk-clock-save.timer \
    ${systemd_system_unitdir}/bpk-clock-shutdown.service \
"
RDEPENDS:${PN} = "util-linux-mountpoint"
