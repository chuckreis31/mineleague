package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: "şu yuvadaki yeteneği kullan".
 * moveX/moveZ: oyuncunun WASD ile gitmek istediği yön (dünya koordinatında), atılmalar için.
 */
public record YetenekKullanPayload(int slot, float moveX, float moveZ) implements CustomPacketPayload {
	public static final Type<YetenekKullanPayload> TYPE = new Type<>(Sampiyonlar.id("yetenek_kullan"));
	public static final StreamCodec<ByteBuf, YetenekKullanPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, YetenekKullanPayload::slot,
			ByteBufCodecs.FLOAT, YetenekKullanPayload::moveX,
			ByteBufCodecs.FLOAT, YetenekKullanPayload::moveZ,
			YetenekKullanPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
