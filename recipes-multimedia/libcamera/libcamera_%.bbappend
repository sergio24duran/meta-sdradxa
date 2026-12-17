# Camera stack: CAMSS (CSIPHY/CSID/VFE) + IMX214 raw sensor on QCM6490.
# The Spectra ISP is not supported yet, so frames come out as raw
# bayer and libcamera's software ISP does debayer/3A: that combination is
# the "simple" pipeline + simple IPA.
LIBCAMERA_PIPELINES = "simple"
EXTRA_OEMESON += "-Dipas=simple"

# libcamerasrc, so GStreamer pipelines can capture from the camera.
PACKAGECONFIG:append = " gst"
