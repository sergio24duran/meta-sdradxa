SUMMARY = "Keep the Wi-Fi and Bluetooth radios off unless a mode turns them on"
DESCRIPTION = "Product mode emits no radio (DEC-016, DEC-018). rfkill \
default_state=0 makes every radio register soft-blocked, so the onboard \
AIC8800D80 cannot transmit until dev or pairing mode runs rfkill unblock. \
systemd-rfkill is masked so a block state saved in a dev session is never \
restored at the next boot."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = "file://bpk-radios-off.conf"

S = "${WORKDIR}"

inherit allarch

do_install() {
    install -d ${D}${nonarch_base_libdir}/modprobe.d
    install -m 0644 ${S}/bpk-radios-off.conf ${D}${nonarch_base_libdir}/modprobe.d/
    install -d ${D}${sysconfdir}/systemd/system
    ln -sf /dev/null ${D}${sysconfdir}/systemd/system/systemd-rfkill.service
    ln -sf /dev/null ${D}${sysconfdir}/systemd/system/systemd-rfkill.socket
}

FILES:${PN} = " \
    ${nonarch_base_libdir}/modprobe.d/bpk-radios-off.conf \
    ${sysconfdir}/systemd/system/systemd-rfkill.service \
    ${sysconfdir}/systemd/system/systemd-rfkill.socket \
"
RDEPENDS:${PN} = "util-linux-rfkill"
