package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: "şu yuvadaki yeteneği kullan".
 * moveX/moveZ: oyuncunun WASD ile gitmek istediği yön (dünya koordinatında), atılmalar için.
 * bayraklar: {@link #BAYRAK_YALNIZ_SAMPIYON}, {@link #BAYRAK_KENDINE}.
 * cubukHedef: nişangâh bir şampiyonun baş üstü bloğundaysa (can çubuğu / adı) o varlığın kimliği, yoksa -1
 * (sunucu doğrular: {@code champion/Hedefleme.cubukBaslat}).
 */
public record YetenekKullanPayload(int slot, float moveX, float moveZ, int bayraklar, int cubukHedef) implements CustomPacketPayload {
	public static final int BAYRAK_YALNIZ_SAMPIYON = 1;
	public static final int BAYRAK_KENDINE = 2;

	public static final Type<YetenekKullanPayload> TYPE = new Type<>(Sampiyonlar.id("yetenek_kullan"));
	public static final StreamCodec<ByteBuf, YetenekKullanPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, YetenekKullanPayload::slot,
			ByteBufCodecs.FLOAT, YetenekKullanPayload::moveX,
			ByteBufCodecs.FLOAT, YetenekKullanPayload::moveZ,
			ByteBufCodecs.VAR_INT, YetenekKullanPayload::bayraklar,
			ByteBufCodecs.VAR_INT, YetenekKullanPayload::cubukHedef,
			YetenekKullanPayload::new);

	public YetenekKullanPayload(int slot, float moveX, float moveZ) {
		this(slot, moveX, moveZ, 0, -1);
	}

	public YetenekKullanPayload(int slot, float moveX, float moveZ, int bayraklar) {
		this(slot, moveX, moveZ, bayraklar, -1);
	}

	public boolean yalnizSampiyon() {
		return (bayraklar & BAYRAK_YALNIZ_SAMPIYON) != 0;
	}

	public boolean kendine() {
		return (bayraklar & BAYRAK_KENDINE) != 0;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
