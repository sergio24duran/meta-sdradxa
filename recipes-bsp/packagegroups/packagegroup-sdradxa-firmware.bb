SUMMARY = "Firmware packages for the Radxa Dragon Q6A (QCM6490)"
DESCRIPTION = "Board-specific firmware: QUP v3 serial engine, GPU, audio DSP, \
compute DSP, video codec, HDMI bridge, plus the AIC8800D80 Wi-Fi/Bluetooth \
driver and firmware when DISTRO_FEATURES has wifi or bluetooth."

LICENSE = "MIT"

inherit packagegroup

# SoC firmware from firmware-qcom-rb3gen2 (same QCM6490 silicon).
# The subpackages use generic qcs6490-* names and contain SoC-level
# blobs (ADSP, CDSP, Adreno zap shader) that are not board-specific.
RRECOMMENDS:${PN} = " \
    sdradxa-firmware-qupv3 \
    linux-firmware-qcom-qcs6490-audio \
    linux-firmware-qcom-qcs6490-compute \
    linux-firmware-qcom-qcs6490-adreno \
    sdradxa-firmware-symlinks \
    ${@bb.utils.contains('DISTRO_FEATURES', 'opengl', 'linux-firmware-qcom-adreno-a660', '', d)} \
    linux-firmware-qcom-vpu-2.0 \
    linux-firmware-lt9611uxc \
    ${@bb.utils.contains_any('DISTRO_FEATURES', 'wifi bluetooth', 'aic8800-usb', '', d)} \
"

# Wi-Fi/BT is a Quectel FCU760K (AIC8800D80) on USB, not the QCS6490's
# WCN6750: the upstream DTS deletes remoteproc_wpss and the wifi node, so the
# ath11k, qcs6490-wifi and qca firmware did nothing on this board.
