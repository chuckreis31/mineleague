#!/usr/bin/env bash
# Minecraft 26.3 ve Fabric API kaynaklarını grep'lenebilir hâle getirir.
#   build/mcsrc/      -> Minecraft kaynakları (.java)
#   build/fabricapi/  -> Fabric API modül jar'larının listesi (javap ile incelemek için)
# Kullanım (proje kökünden): bash araclar/kaynak_ac.sh
set -euo pipefail
cd "$(dirname "$0")/.."

if [ ! -d build/mcsrc/net/minecraft ]; then
	if ! find .gradle/loom-cache/minecraftMaven -name "*sources*.jar" 2>/dev/null | grep -q .; then
		echo "Kaynak jar'ı yok, genSources çalıştırılıyor (1-2 dk)..."
		./gradlew genSources --console=plain -q
	fi
	mkdir -p build/mcsrc
	for j in $(find .gradle/loom-cache/minecraftMaven -name "*sources*.jar"); do
		unzip -qo "$j" -d build/mcsrc
	done
fi
echo "Minecraft kaynakları: build/mcsrc ($(find build/mcsrc -name '*.java' | wc -l) dosya)"

mkdir -p build/fabricapi
find ~/.gradle/caches/modules-2/files-2.1/net.fabricmc.fabric-api -name "*.jar" ! -name "*sources*" > build/fabricapi/jarlar.txt
echo "Fabric API jar listesi: build/fabricapi/jarlar.txt ($(wc -l < build/fabricapi/jarlar.txt) jar)"
