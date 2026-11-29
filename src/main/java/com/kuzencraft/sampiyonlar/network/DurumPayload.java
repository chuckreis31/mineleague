package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: HUD'da gösterilecek durum.
 * sampiyon: boşsa şampiyon seçili değil. sayaclar/maksSayaclar: tick cinsinden bekleme süreleri.
 * yuk: şampiyona özel sayaç (ör. Gümüş Ok yükü). aktifSureler: her yuvadaki aktif etkinin kalan süresi.
 */
public record DurumPayload(String sampiyon, List<Integer> sayaclar, List<Integer> maksSayaclar, int yuk, List<Integer> aktifSureler)
		implements CustomPacketPayload {
	public static final Type<DurumPayload> TYPE = new Type<>(Sampiyonlar.id("durum"));
	public static final StreamCodec<ByteBuf, DurumPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, DurumPayload::sampiyon,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(4)), DurumPayload::sayaclar,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(4)), DurumPayload::maksSayaclar,
			ByteBufCodecs.VAR_INT, DurumPayload::yuk,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(4)), DurumPayload::aktifSureler,
			DurumPayload::new);

	public static final DurumPayload BOS = new DurumPayload("", List.of(0, 0, 0, 0), List.of(0, 0, 0, 0), 0, List.of(0, 0, 0, 0));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
