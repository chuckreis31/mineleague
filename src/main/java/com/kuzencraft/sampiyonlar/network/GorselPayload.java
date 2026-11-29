package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: yetenek görseli (istemcideki efekt motoru çizer).
 * @param tur    efekt türü ({@code GorselEfekt.TUR_*})
 * @param stil   görünüm ({@code STIL_*}: şampiyon sınıflarında, ortakları {@code GorselEfekt}'te); istemci renk/doku seçer
 * @param id     efektin kimliği (mermiyi ya da alanı sonradan bitirmek için), yoksa 0
 * @param varlik takip edilen varlığın kimliği, yoksa -1
 * @param sayilar türe göre konum/boyut/süre parametreleri
 */
public record GorselPayload(int tur, int stil, int id, int varlik, List<Float> sayilar) implements CustomPacketPayload {
	public static final Type<GorselPayload> TYPE = new Type<>(Sampiyonlar.id("gorsel"));
	public static final StreamCodec<ByteBuf, GorselPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, GorselPayload::tur,
			ByteBufCodecs.VAR_INT, GorselPayload::stil,
			ByteBufCodecs.VAR_INT, GorselPayload::id,
			ByteBufCodecs.VAR_INT, GorselPayload::varlik,
			ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(16)), GorselPayload::sayilar,
			GorselPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
