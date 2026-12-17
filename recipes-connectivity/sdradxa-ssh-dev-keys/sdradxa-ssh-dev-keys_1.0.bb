SUMMARY = "Root SSH authorized_keys for sdradxa boards, from the build config"
DESCRIPTION = "Installs /home/root/.ssh/authorized_keys from \
SDRADXA_SSH_AUTHORIZED_KEYS, set in local.conf (one public key per line, \
separated by \\n). The layer ships no key: with the variable empty the \
package is empty and nobody can log in over SSH. No host key either: \
dropbear generates one per board."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SDRADXA_SSH_AUTHORIZED_KEYS ??= ""

S = "${WORKDIR}"

inherit allarch

do_install() {
    if [ -n "${SDRADXA_SSH_AUTHORIZED_KEYS}" ]; then
        install -d -m 0700 ${D}/home/root/.ssh
        printf '%b\n' "${SDRADXA_SSH_AUTHORIZED_KEYS}" > ${D}/home/root/.ssh/authorized_keys
        chmod 0600 ${D}/home/root/.ssh/authorized_keys
    fi
}

ALLOW_EMPTY:${PN} = "1"
FILES:${PN} = "/home/root/.ssh"
RDEPENDS:${PN} = "dropbear"
