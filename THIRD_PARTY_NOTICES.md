# Third-party notices — Deff Browser A v1.4.0

## aria2 / aria2-kmp

- Maven artifact: `cn.enaium.aria2:aria2-kmp-android:1.0.0-fixed.1.37.0`
- Upstream binding: https://github.com/Enaium/aria2-kmp
- Upstream engine: aria2 1.37.0 — https://github.com/aria2/aria2
- License: GNU General Public License, version 2 or (at your option) any later version (GPL-2.0-or-later).
- License text: `COPYING-ARIA2-GPL-2.0.txt`.

The binding is compiled with Kotlin 2.4.21; this project uses Kotlin Gradle Plugin 2.5.0 so its compiler can consume that metadata while remaining aligned with AGP 9.4.1 / Gradle 9.6.0.

The current published Android ARM64 build of this binding does not enable an HTTPS/TLS backend. Deff therefore uses this engine for BitTorrent `.torrent` files and magnet URIs; browser HTTP(S) downloads remain on Deff's own HTTP range-transfer implementation. HTTPS trackers are also unavailable in this build; DHT and UDP/HTTP trackers may work when supplied. Do not route HTTPS browser downloads through this aria2 ARM64 build.

The app's `arm64-v8a` ABI filter is intended to keep only ARM64 native code in the final APK/AAB. Verify the packaged ABIs in the Codemagic artifacts before distribution.

**Distribution note:** aria2 is GPL-2.0-or-later. Before distributing an APK/AAB containing it, review and satisfy the applicable GPL source-code, license-notice, and redistribution requirements for the complete combined work and the exact binary version. This notice is not legal advice. The upstream binding was newly published in December 2026 and has not yet been validated in this Deff build; treat the first Codemagic build and device test as mandatory.
