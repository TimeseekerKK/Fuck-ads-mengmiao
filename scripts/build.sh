#!/usr/bin/env bash
# 备用构建路径：不依赖 Android Gradle Plugin / Android SDK 35。
# 适用于只有 aapt2 + dalvik-exchange(dx) + apksigner 的环境（例如 arm64 proot 容器）。
#
# 依赖：
#   - JDK 17+（javac 以 --release 8 输出）
#   - aapt2、zipalign、apksigner（Android build-tools 或发行版包）
#   - dalvik-exchange（Debian 包 dalvik-exchange，提供 dx）
#   - libxposed API 102 的 classes.jar（从 io.github.libxposed:api:102.0.0 的 .aar 中解出）
#   - android.jar（任意 API ≥ 26 的 platforms/android-XX/android.jar）
#
# 需设置的环境变量：
#   XPOSED_API_JAR   libxposed API 102 classes.jar 路径
#   ANDROID_JAR      android.jar 路径
#   KEYSTORE         你的签名密钥库路径（未设置时只产出未签名包）
#   KS_PASS          keystore 口令
#   KEY_PASS         密钥口令（未设置则等于 KS_PASS）
#
# 用法：XPOSED_API_JAR=... ANDROID_JAR=... KEYSTORE=... KS_PASS=... ./scripts/build.sh

set -euo pipefail

: "${XPOSED_API_JAR:?请设置 XPOSED_API_JAR}"
: "${ANDROID_JAR:?请设置 ANDROID_JAR}"

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

OUT_DIR="$ROOT/build/manual"
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR/resflat"

echo "== 编译 Java =="
javac --release 8 -encoding UTF-8 \
  -cp "$XPOSED_API_JAR:$ANDROID_JAR" \
  -d "$OUT_DIR/classes" \
  $(find src/main/java -name '*.java')

echo "== dx =="
dalvik-exchange --dex --min-sdk-version=26 --output="$OUT_DIR/classes.dex" "$OUT_DIR/classes" >/dev/null

echo "== aapt2 compile / link =="
aapt2 compile --dir module/res -o "$OUT_DIR/resflat"
aapt2 link -o "$OUT_DIR/base.apk" \
  --manifest module/AndroidManifest.xml \
  -I "$ANDROID_JAR" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 44 --version-name 2.6.8 \
  "$OUT_DIR"/resflat/values_strings.arsc.flat

echo "== 打包 dex 与 LSPosed 配置 =="
zip -q -X "$OUT_DIR/base.apk" -j "$OUT_DIR/classes.dex"
(cd module/unknown && zip -q -X -r "$OUT_DIR/base.apk" META-INF/xposed)

echo "== zipalign =="
zipalign -f 4 "$OUT_DIR/base.apk" "$OUT_DIR/aligned.apk"

if [ -n "${KEYSTORE:-}" ]; then
  echo "== 签名 =="
  apksigner sign \
    --ks "$KEYSTORE" \
    --ks-pass "pass:${KS_PASS:?请设置 KS_PASS}" \
    --key-pass "pass:${KEY_PASS:-${KS_PASS}}" \
    --v1-signing-enabled true --v2-signing-enabled true \
    --out "$ROOT/build/mm-2.6.8-unsigned.apk" "$OUT_DIR/aligned.apk"
  apksigner verify --print-certs "$ROOT/build/mm-2.6.8-unsigned.apk" | head -3
  echo "产物：$ROOT/build/mm-2.6.8-unsigned.apk"
else
  cp "$OUT_DIR/aligned.apk" "$ROOT/build/mm-2.6.8-unsigned.apk"
  echo "未设置 KEYSTORE，已产出未签名包：$ROOT/build/mm-2.6.8-unsigned.apk"
  echo "签名后再安装（未签名包 LSPosed 不会加载）。"
fi
