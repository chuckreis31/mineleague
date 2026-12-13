package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → yalnız hasar alan oyuncu (Ar-Ge 27 C, {@code stat/HasarYonu}): bu tick'te aldığın hasar. İstemci ekran kenarını
 * kırmızı parlatır ({@code client/KendiDurumHud}) ve nişangâhın çevresinde hasarın geldiği yönü gösterir.
 * <p>Sis/adalet: {@code yonler} yalnız o an sana görünen kaynakların yönüdür (sis, çalı, görünmezlik:
 * {@code OtomatikSaldiri.hedefOlabilir} ile aynı ölçüt); görünmeyen kaynağın hasarı yalnız {@code oran}'a girer. Varlık
 * kimliği ve konum gitmez, yalnız yatay açı.
 * @param oran bu tick'te alınan toplam kayıp (can + kalkan) / azami can
 * @param yonler görünen kaynakların dünya yatay açısı (derece; Minecraft yaw'ı gibi: 0 = +z, 90 = -x), aynı kaynak bir kez
 */
public record HasarYonuPayload(float oran, List<Float> yonler) implements CustomPacketPayload {
	/** Bir pakette en çok yön. */
	public static final int EN_COK = 8;
	public static final Type<HasarYonuPayload> TYPE = new Type<>(Sampiyonlar.id("hasar_yonu"));
	public static final StreamCodec<ByteBuf, HasarYonuPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.FLOAT, HasarYonuPayload::oran,
			ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(EN_COK)), HasarYonuPayload::yonler,
			HasarYonuPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
