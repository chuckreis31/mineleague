package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu (Ar-Ge 13 §3): kalıp modunda oyuncu yeri onayladı. {@code koken} = yerel (0,0,0)'ın dünyadaki yeri
 * ({@code VadiYerlesimi} kx/ky/kz). Sunucu doğrular ve sohbette son onayı sorar ({@code mac.yerlesim.Yerlesim#kalipOnayi}).
 */
public record KalipOnayPayload(BlockPos koken) implements CustomPacketPayload {
	public static final Type<KalipOnayPayload> TYPE = new Type<>(Sampiyonlar.id("kalip_onay"));
	public static final StreamCodec<ByteBuf, KalipOnayPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, KalipOnayPayload::koken, KalipOnayPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
