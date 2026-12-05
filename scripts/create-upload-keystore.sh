#!/usr/bin/env bash
# 플레이스토어 업로드 키를 만들고 keystore.properties 를 채운다.
# 개인 키는 이 컴퓨터에만 생성된다. 잃어버리지 않게 따로 백업해 두세요.
set -euo pipefail
cd "$(dirname "$0")/.."

STORE=keystore/upload-keystore.jks
ALIAS=upload

if [[ -e "$STORE" || -e keystore.properties ]]; then
  echo "이미 $STORE 또는 keystore.properties 가 있습니다. 덮어쓰지 않습니다." >&2
  exit 1
fi

KEYTOOL=keytool
if ! command -v keytool >/dev/null 2>&1; then
  # Android Studio 에 들어 있는 JDK (macOS)
  KEYTOOL="/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool"
fi

read -r -s -p "키스토어 비밀번호 (6자 이상): " PASS; echo
read -r -s -p "한 번 더: " PASS2; echo
[[ "$PASS" == "$PASS2" ]] || { echo "비밀번호가 다릅니다." >&2; exit 1; }
[[ ${#PASS} -ge 6 ]] || { echo "6자 이상이어야 합니다." >&2; exit 1; }
read -r -p "이름 또는 개발자명 (인증서 CN): " CN

mkdir -p keystore
# PKCS12 키스토어는 키 비밀번호가 키스토어 비밀번호와 같다
"$KEYTOOL" -genkeypair -v \
  -keystore "$STORE" -storetype PKCS12 \
  -alias "$ALIAS" -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$PASS" -keypass "$PASS" \
  -dname "CN=$CN"

umask 077
cat > keystore.properties <<PROPS
storeFile=$STORE
storePassword=$PASS
keyAlias=$ALIAS
keyPassword=$PASS
PROPS

echo
echo "완료: $STORE, keystore.properties"
echo "두 파일과 비밀번호를 안전한 곳(비밀번호 관리자 등)에 백업하세요."
