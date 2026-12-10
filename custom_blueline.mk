#
# Copyright (C) 2018-2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# Inherit some common PixelOS stuff.
$(call inherit-product, vendor/custom/config/common_full_phone.mk)

# Inherit device configuration
$(call inherit-product, device/google/crosshatch/aosp_blueline.mk)

include device/google/crosshatch/blueline/device-lineage.mk

# Device identifier. This must come after all inclusions
PRODUCT_BRAND := google
PRODUCT_MODEL := Pixel 3
PRODUCT_NAME := custom_blueline

# Boot animation
TARGET_SCREEN_HEIGHT := 2160
TARGET_SCREEN_WIDTH := 1080
TARGET_BOOT_ANIMATION_RES := 1080
# Pixel 3 bootloader sets androidboot.theme=1 (ro.boot.theme=1), which makes
# BootAnimation look for /product/media/bootanimation-dark.zip instead of
# PixelOS's /product/media/bootanimation.zip.
PRODUCT_COPY_FILES += \
    vendor/custom/bootanimation/bootanimation_1080.zip:$(TARGET_COPY_OUT_PRODUCT)/media/bootanimation-dark.zip

PRODUCT_BUILD_PROP_OVERRIDES += \
    DeviceProduct=blueline

$(call inherit-product, vendor/google/blueline/blueline-vendor.mk)

# Legacy EuiccGoogle (D.2.0.386551598) crashes parsing Android 17 Expressive SUW colors
# Strip Japanese FeliCa (Osaifu-Keitai), carrier bloat, and YouTube Music
PRODUCT_PACKAGES_REMOVE += \
    PixelSetupWizardOverlayExpressive_GMS \
    MobileFeliCaClient \
    MobileFeliCaMenuMainApp \
    MobileFeliCaSettingApp \
    MobileFeliCaWebPlugin \
    MobileFeliCaWebPluginBoot \
    MyVerizonServices \
    VZWAPNLib \
    ConnMO \
    DCMO \
    AppDirectedSMSService \
    WfcActivation \
    OBDM_Permissions \
    obdm_stub \
    Music

# Include PixelOS Updater for local and GitHub incremental A/B updates
PRODUCT_PACKAGES += \
    Updater

# Keep APEXes uncompressed on /system instead of decompressing onto /data F2FS
OVERRIDE_PRODUCT_COMPRESSED_APEX := false

