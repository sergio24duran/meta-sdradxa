# meta-sdradxa

Yocto/OpenEmbedded BSP layer (scarthgap) for Radxa boards with Qualcomm SoCs.

## Supported boards

| Board | SoC | Machine |
|-------|-----|---------|
| [Radxa Dragon Q6A](https://radxa.com/products/dragon/q6a/) | QCS6490 | `sdradxa-dragon-q6a` |

Working on the Dragon Q6A: boot from SD through systemd-boot, A/B root
filesystems and boot-counted kernel/DTB updates, read-only rootfs with a RAM
overlay, Ethernet (RTL8168h), SSH (keys only), GPIO, ADSP/CDSP remoteproc,
the Hexagon NPU through QNN (QAIRT 2.43, supplied by you), the IMX214 camera
on CAM1 with libcamera, a UART for a flight controller, UFS storage, the
hardware watchdog, and Wi-Fi 6 / Bluetooth 5.4.

Not done yet: GPU acceleration, hardware video codec, USB gadget mode,
camera autofocus and colour tuning, and an RTC (the board has none).

## Layer dependencies

All on the **scarthgap** branch.

| Layer | Repository |
|-------|------------|
| poky (meta, meta-poky) | https://git.yoctoproject.org/poky |
| meta-oe, meta-python, meta-multimedia | https://github.com/openembedded/meta-openembedded |
| meta-qcom | https://github.com/qualcomm-linux/meta-qcom |

## Quick start

```bash
git clone -b scarthgap https://git.yoctoproject.org/poky
git clone -b scarthgap https://github.com/openembedded/meta-openembedded.git
git clone -b scarthgap https://github.com/qualcomm-linux/meta-qcom.git
git clone -b develop https://github.com/sergio24duran/meta-sdradxa.git
source poky/oe-init-build-env build
```

`conf/bblayers.conf` (adjust the paths):

```bitbake
BBLAYERS ?= " \
    /path/to/poky/meta \
    /path/to/poky/meta-poky \
    /path/to/meta-openembedded/meta-oe \
    /path/to/meta-openembedded/meta-python \
    /path/to/meta-openembedded/meta-multimedia \
    /path/to/meta-qcom \
    /path/to/meta-sdradxa \
"
```

`conf/local.conf`:

```bitbake
MACHINE = "sdradxa-dragon-q6a"
# Tested configuration (the A/B tools and mounts are systemd units):
DISTRO_FEATURES:append = " systemd usrmerge"
VIRTUAL-RUNTIME_init_manager = "systemd"

# SD card size: picks wic/sdradxa-dragon-q6a-<size>.wks (8g, 16g, 32g, 64g).
# Default 16g, which fits 16 GB and larger media; pick a bigger layout to use
# the space (64g needs about 48.5 GiB).
SDCARD_SIZE = "16g"

# Access: the layer ships no key and no password.
# Public keys allowed to log in as root over SSH ("\n" between keys):
SDRADXA_SSH_AUTHORIZED_KEYS = "ssh-ed25519 AAAA... you@host"
# Root over SSH by key, root autologin on the serial console:
EXTRA_IMAGE_FEATURES = "allow-root-login empty-root-password serial-autologin-root"
```

Do not use `debug-tweaks` (the Poky sample `local.conf` sets it): the images
refuse password logins over SSH anyway (dropbear `-s`), but it also allows
empty passwords elsewhere.

```bash
bitbake sdradxa-image-minimal
```

| Recipe | Contents |
|--------|----------|
| `sdradxa-image-minimal` | Bring-up image: systemd, bash, util-linux, dropbear, A/B tools, watchdog, board firmware, Wi-Fi/BT driver |
| `packagegroup-sdradxa-connectivity` | Ethernet configuration (RTL8168h firmware, systemd-networkd) |
| `packagegroup-sdradxa-ai` | QNN runtime and FastRPC for the Hexagon NPU (needs QAIRT, see below) |
| `packagegroup-sdradxa-camera` | libcamera (simple pipeline, software ISP) and GStreamer for the IMX214 |
| `packagegroup-sdradxa-pytools` | Python 3 with numpy and OpenCV |

Add the package groups you need to `IMAGE_INSTALL` in your own image recipe
(`require recipes-core/images/sdradxa-image-minimal.bb`).

QNN / NPU: the Qualcomm AI Runtime is proprietary and is not redistributed
here. Download QAIRT 2.43.0.260128 from softwarecenter.qualcomm.com, repack it
as `v2.43.0.260128.zip` and put it in `DL_DIR` (or set `QAIRT_DIR`); see
[docs/qnn-sdk-integration.md](docs/qnn-sdk-integration.md).

## Flashing

The build produces a complete SD card image:

```bash
DEPLOY=build/tmp/deploy/images/sdradxa-dragon-q6a
sudo bmaptool copy ${DEPLOY}/sdradxa-image-minimal-sdradxa-dragon-q6a.rootfs.wic.gz /dev/sdX
# or
gunzip -c ${DEPLOY}/sdradxa-image-minimal-sdradxa-dragon-q6a.rootfs.wic.gz \
  | sudo dd of=/dev/sdX bs=4M status=progress iflag=fullblock conv=fsync
```

Partitions have fixed sizes (no resize step):

| # | Label | Type | Size (8g / 16g / 32g / 64g) | Content |
|---|-------|------|-----------------------------|---------|
| 1 | `efi` | FAT, GPT EF00 | 512 MiB | systemd-boot, loader entries, kernel banks, DTB, `slot.conf` |
| 2 | `rootfs_a` | ext4 | 2 / 4 / 8 / 8 GiB | root filesystem, slot A |
| 3 | `rootfs_b` | ext4 | 2 / 4 / 8 / 8 GiB | root filesystem, slot B |
| 4 | `data` | ext4 | 2 / 4 / 8 / 32 GiB | persistent data, `/mnt/sdcard` |

The on-board UFS (label `ufs-data`) is mounted at `/mnt/ufscard`.

## Boot chain

```
SPI NOR: Qualcomm EDK2 UEFI (untouched)
 └─ ESP EFI/BOOT/BOOTAA64.EFI = systemd-boot
     └─ loader entry: bpk-good (known good) or a staged bpk-new+N candidate
         └─ EFI/bpk/<0|1>/Image.efi (kernel + initramfs) and bpk.dtb
             └─ initramfs: slot.conf on the ESP -> rootfs_a or rootfs_b
                 └─ read-only rootfs + tmpfs overlay -> systemd
```

- Kernel command line: `CONFIG_CMDLINE="earlycon console=ttyMSM0,115200n8 ro"`
  with `CONFIG_CMDLINE_EXTEND`. There is no `root=`: the initramfs picks the
  slot.
- Kernel/DTB updates go to the inactive bank as a candidate with three boot
  attempts (`ab-kernel`); one that never reaches `boot-complete.target` falls
  back to `bpk-good` without touching the SD card.
- Rootfs updates go to the inactive slot (`ab-update`); after three boots
  without `ab-mark-good` the initramfs switches back to the other slot.
- The DTB is the UEFI firmware's device tree plus overlays for CAM1 (IMX214)
  and a UART with flow control (`sdradxa-dtb-overlays`), loaded by
  systemd-boot's `devicetree` directive.

Details and the update flow: [docs/boot-chain.md](docs/boot-chain.md).

## Access

No default password. Log in as root over SSH with a key from
`SDRADXA_SSH_AUTHORIZED_KEYS`, or on the serial console (autologin with the
features above).

Serial console: UART0 on the 40-pin header (GND pin 6, board TX pin 8, board
RX pin 10), 115200 8N1.

dropbear generates the SSH host key at boot; because the rootfs overlay is
volatile it changes on every boot unless your image keeps it on persistent
storage (the `data` partition or the UFS) and links it into `/etc/dropbear`.

## Kernel: linux-qcom-next 7.0

`linux-qcom-next` builds Qualcomm's mainline-tracking kernel
([qualcomm-linux/kernel](https://github.com/qualcomm-linux/kernel), tag
`qcom-next-7.0-20260507`). meta-qcom carries this recipe only on master, so
this layer provides it for scarthgap. The machine selects it.

Configuration: `defconfig` + `qcom.config` + `prune.config` +
`recipes-kernel/linux/linux-qcom-next/configs/sdradxa-dragon-q6a.cfg`, which
adds the command line above, initramfs and overlayfs support, built-in
SD/MMC and VFAT, the RTL8168h Ethernet driver, and the IMX214 and QUP
GENI I2C/SPI modules.

## Wi-Fi and Bluetooth: AIC8800D80 over USB

The Dragon Q6A's Wi-Fi 6 / Bluetooth 5.4 is a Quectel FCU760K module
(AICSemi AIC8800D80) on port 4 of the onboard USB 2.0 hub, not the QCS6490's
integrated WCN6750: the upstream DTS deletes `remoteproc_wpss` and the `wifi`
node and describes `wifi@4 { compatible = "usba69c,8d80"; }` under the hub.
Mainline has no driver for it, so `aic8800-usb` builds Radxa's packaging of
the vendor driver ([radxa-pkg/aic8800](https://github.com/radxa-pkg/aic8800))
out of tree, with Radxa's quilt series applied.

| Module | Binds | Role |
|--------|-------|------|
| `aic_load_fw` | `a69c:8d80` | Uploads the Wi-Fi firmware and the BT patch; the chip then re-enumerates as `a69c:8d81` |
| `aic8800_fdrv` | `a69c:8d81` interface 2 | Wi-Fi (cfg80211 FullMAC), `wlan0` |
| `aic_btusb` | `a69c:8d81` interfaces 0-1 | Bluetooth HCI for BlueZ, `hci0` |

- Firmware: `/lib/firmware/aic8800_fw/USB/aic8800D80/`, opened with
  `filp_open()` (not `request_firmware()`), so the path must match exactly.
- All three modules load at boot (`modules-load.d`). The Bluetooth interfaces
  also match mainline `btusb`; `aic_btusb`, registered first, takes them.
- Bump `SRCREV` in `aic8800-usb_git.bb` with every kernel bump: Radxa adds one
  `fix-linux-X.Y-build.patch` per kernel release.
- To keep both radios off until something unblocks them, ship
  `options rfkill default_state=0` in a `modprobe.d` file; unblock with
  `rfkill unblock wifi|bluetooth`.

```bash
cat /sys/bus/usb/devices/1-1.4/idProduct       # 8d81 once the firmware is up
readlink /sys/bus/usb/devices/1-1.4:1.*/driver # aic_btusb x2, aic8800_fdrv
rfkill unblock wifi && ip link set wlan0 up && iw dev wlan0 scan
rfkill unblock bluetooth && bluetoothctl power on && bluetoothctl scan on
```

## Adding a board

1. A new SoC gets `conf/machine/include/sdradxa-<soc>.inc`.
2. Create `conf/machine/sdradxa-<board>.conf` requiring it.
3. Add the machine to `COMPATIBLE_MACHINE` in `sdradxa-image-minimal.bb`.
4. Board kernel options: a `.cfg` fragment under
   `recipes-kernel/linux/linux-qcom-next/configs/`, added with
   `SRC_URI:append:<machine>` in the kernel recipe.
5. A different partition layout: new `.wks` files in `wic/`.

## Troubleshooting

| Symptom | Cause | Fix |
|---------|-------|-----|
| Nothing on the serial console | Wrong port or speed | 115200 8N1 on UART0 |
| systemd-boot menus flash by on their own, the kernel hangs after "Exit EBS", or the board loops in XBL's USB download mode | The USB-UART adapter's TX drives the board's RX (pin 10) during boot | Wire only GND and board TX (pin 8) while booting; connect RX once the system is up |
| UEFI shows but does not try the SD card | Partition 1 is not GPT type EF00 | Reflash; the `.wks` sets `--part-type EF00` |
| A new kernel or DTB does not boot | Bad candidate | Power-cycle; after three attempts systemd-boot boots `bpk-good` |
| Board loops in DLOAD (SBL1 banner every ~6 s) | PMIC recorded a warm reset from a kernel panic | Hold the power button for 8-10 s |
| `Permission denied (publickey)` | Your key is not in `SDRADXA_SSH_AUTHORIZED_KEYS` | Add it and rebuild, or use the serial console |
| `qnn-sdk`: `v2.43.0.260128.zip not found` | QAIRT not supplied | Put the zip in `DL_DIR` or `QAIRT_DIR` |

## UEFI firmware

The Dragon Q6A needs SPI boot firmware **20251230 or newer**; check the
version in the UEFI menu. Updates go through EDL mode (hold the button next
to the audio jack while connecting USB 3 to a PC):
https://docs.radxa.com/en/dragon/q6a/low-level-dev/bios

## License

MIT. See [LICENSE](LICENSE).
