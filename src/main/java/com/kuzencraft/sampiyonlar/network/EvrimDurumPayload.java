package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: yetenek evrimi durumu ({@code champion/YetenekEvrimi}; yalnız evrilen şampiyon oynayana, değişince).
 * sampiyon: boşsa evrim yok. tur: 0 seçimle (puan harcanır), 1 eşikle (kendiliğinden). evrilen: evrilmiş yuvaların bit
 * alanı. secilebilir: şu an seçilebilen yuvaların bit alanı. puan: harcanmamış evrim puanı. bekleyen: süren evrimin yuvası
 * (-1 yok), kalan/toplam tick. parca: biriken parça (parçalı kuralda; değilse -1), parcaBedeli. ilerleme: eşikli kuralda
 * yuva başına eşiğe ilerleme yüzdesi (0-100; evrimsiz yuva -1).
 */
public record EvrimDurumPayload(String sampiyon, int tur, int evrilen, int secilebilir, int puan, int bekleyen, int kalan, int toplam,
		int parca, int parcaBedeli, List<Integer> ilerleme) implements CustomPacketPayload {
	public static final EvrimDurumPayload BOS = new EvrimDurumPayload("", 0, 0, 0, 0, -1, 0, 0, -1, 0, List.of(-1, -1, -1, -1));
	public static final Type<EvrimDurumPayload> TYPE = new Type<>(Sampiyonlar.id("evrim_durum"));
	private static final StreamCodec<ByteBuf, List<Integer>> DORT = ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(4));
	public static final StreamCodec<ByteBuf, EvrimDurumPayload> CODEC = new StreamCodec<>() {
		@Override
		public EvrimDurumPayload decode(ByteBuf b) {
			return new EvrimDurumPayload(ByteBufCodecs.STRING_UTF8.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
					ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
					ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), DORT.decode(b));
		}

		@Override
		public void encode(ByteBuf b, EvrimDurumPayload p) {
			ByteBufCodecs.STRING_UTF8.encode(b, p.sampiyon);
			ByteBufCodecs.VAR_INT.encode(b, p.tur);
			ByteBufCodecs.VAR_INT.encode(b, p.evrilen);
			ByteBufCodecs.VAR_INT.encode(b, p.secilebilir);
			ByteBufCodecs.VAR_INT.encode(b, p.puan);
			ByteBufCodecs.INT.encode(b, p.bekleyen);
			ByteBufCodecs.VAR_INT.encode(b, p.kalan);
			ByteBufCodecs.VAR_INT.encode(b, p.toplam);
			ByteBufCodecs.INT.encode(b, p.parca);
			ByteBufCodecs.VAR_INT.encode(b, p.parcaBedeli);
			DORT.encode(b, p.ilerleme);
		}
	};

	public boolean evrildi(int slot) {
		return (evrilen & (1 << slot)) != 0;
	}

	public boolean secilebilir(int slot) {
		return (secilebilir & (1 << slot)) != 0;
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
