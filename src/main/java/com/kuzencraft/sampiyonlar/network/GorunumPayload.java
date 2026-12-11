package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci ({@code stat/BirimGorunumu}, değişince): bu oyuncunun gördüğü birimlerin dışarıdan görünen durumu
 * (Ar-Ge 23 A3/A5/A6/A9/A11): halkalar, kitle kontrol süresi, Ağır Yara, infaz eşiği, kalkanlar, orman canavarının sabrı.
 * Liste her seferinde tamdır: listede olmayan birimin durumu istemcide silinir (varsayılan: hiçbir şey yok). Sisteki /
 * görünmeyen birim listeye girmez (hile önlemi).
 */
public record GorunumPayload(List<Satir> satirlar, List<Canavar> canavarlar) implements CustomPacketPayload {
	// Satir.bitler
	public static final int MAVI = 1, KIRMIZI = 2, BARON = 4, YON = 8, BUYU_SIPERI = 16, AGIR_YARA = 32,
			GORULDUN = 64, GUCLU_DONUS = 128, BARON_MINYON = 256;

	/**
	 * @param kimlik varlık kimliği @param bitler yukarıdaki bitler @param kk {@code KitleKontrol.KkTuru} sırası (0 = yok)
	 * @param kkBitis KK'nin bittiği oyun zamanı (level gameTime) @param kkToplam KK'nin toplam süresi (tick)
	 * @param infaz izleyenin bu birimdeki infaz eşiği (binde; 0 = yok) @param kalkan normal kalkan (emilim, Minecraft canı)
	 * @param buyuKalkani büyü hasarı kalkanı (Minecraft canı) @param fizikselKalkan fiziksel hasar kalkanı (Minecraft canı)
	 */
	public record Satir(int kimlik, int bitler, int kk, long kkBitis, int kkToplam, int infaz, float kalkan, float buyuKalkani,
			float fizikselKalkan) {
		public static final StreamCodec<ByteBuf, Satir> CODEC = new StreamCodec<>() {
			@Override
			public Satir decode(ByteBuf b) {
				return new Satir(ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
						ByteBufCodecs.VAR_LONG.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b),
						b.readFloat(), b.readFloat(), b.readFloat());
			}

			@Override
			public void encode(ByteBuf b, Satir s) {
				ByteBufCodecs.VAR_INT.encode(b, s.kimlik);
				ByteBufCodecs.VAR_INT.encode(b, s.bitler);
				ByteBufCodecs.VAR_INT.encode(b, s.kk);
				ByteBufCodecs.VAR_LONG.encode(b, s.kkBitis);
				ByteBufCodecs.VAR_INT.encode(b, s.kkToplam);
				ByteBufCodecs.VAR_INT.encode(b, s.infaz);
				b.writeFloat(s.kalkan);
				b.writeFloat(s.buyuKalkani);
				b.writeFloat(s.fizikselKalkan);
			}
		};

		public boolean var(int bit) {
			return (bitler & bit) != 0;
		}
	}

	/**
	 * Saldırıya geçmiş ya da dönen orman canavarı (A9 sabır çubuğu + çekme sınırı halkası).
	 * @param ev kamp noktası @param tasma tasma yarıçapı (blok) @param hedef kovaladığı oyuncunun kimliği (-1 yok)
	 * @param donuyor kampa dönüyor (sıfırlanıyor)
	 */
	public record Canavar(int kimlik, float evX, float evY, float evZ, float tasma, int hedef, boolean donuyor) {
		public static final StreamCodec<ByteBuf, Canavar> CODEC = new StreamCodec<>() {
			@Override
			public Canavar decode(ByteBuf b) {
				return new Canavar(ByteBufCodecs.VAR_INT.decode(b), b.readFloat(), b.readFloat(), b.readFloat(), b.readFloat(),
						ByteBufCodecs.VAR_INT.decode(b) - 1, b.readBoolean());
			}

			@Override
			public void encode(ByteBuf b, Canavar c) {
				ByteBufCodecs.VAR_INT.encode(b, c.kimlik);
				b.writeFloat(c.evX);
				b.writeFloat(c.evY);
				b.writeFloat(c.evZ);
				b.writeFloat(c.tasma);
				ByteBufCodecs.VAR_INT.encode(b, c.hedef + 1);
				b.writeBoolean(c.donuyor);
			}
		};
	}

	public static final GorunumPayload BOS = new GorunumPayload(List.of(), List.of());
	public static final Type<GorunumPayload> TYPE = new Type<>(Sampiyonlar.id("gorunum"));
	public static final StreamCodec<ByteBuf, GorunumPayload> CODEC = StreamCodec.composite(
			Satir.CODEC.apply(ByteBufCodecs.list(512)), GorunumPayload::satirlar,
			Canavar.CODEC.apply(ByteBufCodecs.list(64)), GorunumPayload::canavarlar,
			GorunumPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
