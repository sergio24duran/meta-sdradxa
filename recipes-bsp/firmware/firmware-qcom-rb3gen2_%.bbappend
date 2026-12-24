# linux-firmware moved LICENSE.qcom into LICENSES/, so meta-qcom scarthgap's
# URL now returns 404 and a fresh build fails in do_fetch. Same file, same
# sha256: fetch it from the new path. Reported by ben-auo.
LINUX_FW_PLAIN = "https://git.kernel.org/pub/scm/linux/kernel/git/firmware/linux-firmware.git/plain"
SRC_URI:remove = "${LINUX_FW_PLAIN}/${LICENSE_FILE};name=license"
SRC_URI:append = " ${LINUX_FW_PLAIN}/LICENSES/${LICENSE_FILE};name=license"
