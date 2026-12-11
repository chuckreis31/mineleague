package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * İstemci → sunucu: seçimin son hazırlığında takım içi şampiyon takası (Ar-Ge 23 A14, {@code mac/SecimTakasi}; her işlem
 * sunucuda denetlenir).
 * @param islem işlem türü (aşağıdaki sabitler)
 * @param hedef takas istenen takım arkadaşının adı ({@link #ISTE}; öbürlerinde boş)
 */
public record SecimTakasPayload(int islem, String hedef) implements CustomPacketPayload {
	public static final int ISTE = 0, KABUL = 1, RET = 2;

	public static final Type<SecimTakasPayload> TYPE = new Type<>(Sampiyonlar.id("secim_takas"));
	public static final StreamCodec<ByteBuf, SecimTakasPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, SecimTakasPayload::islem,
			ByteBufCodecs.stringUtf8(64), SecimTakasPayload::hedef,
			SecimTakasPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
