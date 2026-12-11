package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci (Ar-Ge 23 A15, LoL izleyici yayını): maçı izleyen <b>tam görüşlü</b> izleyiciye ({@code Sis.serbestGorur})
 * iki takımın on oyuncusu (şampiyon, seviye, can, kaynak, ulti ve sihirdar büyüsü beklemeleri, doğma sayacı), takımların
 * değeri (altın + eşya, {@code Dukkan.deger}), seçili görüş ve kameranın kilitlendiği oyuncu. Ortak sisteki izleyiciye ve
 * maçtaki oyuncuya hiç gitmez ({@code mac/IzleyiciYayini}); {@link #BOS} = şerit kapanır. Yarım saniyede bir, yalnız değişince.
 *
 * @param gorus   seçili görüş: {@link #TAM}, {@link #IKISI}, {@link #MAVI}, {@link #KIRMIZI}
 * @param kamera  kameranın kilitlendiği oyuncunun varlık kimliği (-1 = serbest)
 * @param maviAltin takımın değeri (kırmızı için {@code kirmiziAltin})
 */
public record IzleyiciPayload(byte gorus, int kamera, int maviAltin, int kirmiziAltin, List<Oyuncu> oyuncular) implements CustomPacketPayload {
	public static final Type<IzleyiciPayload> TYPE = new Type<>(Sampiyonlar.id("izleyici"));
	public static final IzleyiciPayload BOS = new IzleyiciPayload((byte) 0, -1, 0, 0, List.of());

	/** Görüş: tam (sis yok), iki takımın birleşik görüşü, mavi takımın, kırmızı takımın. Sıra = tuşla geçiş sırası. */
	public static final byte TAM = 0, IKISI = 1, MAVI = 2, KIRMIZI = 3, GORUS_SAYISI = 4;

	/**
	 * @param takim       0 mavi, 1 kırmızı
	 * @param id          varlık kimliği (kameraya kilitlenmek için)
	 * @param can         can yüzdesi 0-100
	 * @param kaynak      kaynak yüzdesi 0-100; çubuksuz şampiyonda -1
	 * @param kaynakTur   {@code stat.KaynakCubugu.Tur} sırası (çubuk rengi)
	 * @param ulti        ultinin kalan saniyesi (0 hazır, -2 öğrenilmedi)
	 * @param ultiToplam  ultinin toplam beklemesi (sn; saat gölgesi için)
	 * @param buyu1       sihirdar büyüsü kimlikleri ve kalan / toplam beklemeleri (sn)
	 * @param dogma       ölüyse yeniden doğmaya kalan saniye (0 = canlı)
	 */
	public record Oyuncu(byte takim, int id, String ad, String sampiyon, byte seviye, byte can, byte kaynak, byte kaynakTur,
			short ulti, short ultiToplam, String buyu1, short buyu1Kalan, short buyu1Toplam, String buyu2, short buyu2Kalan,
			short buyu2Toplam, short dogma) {
		public boolean olu() {
			return dogma > 0;
		}
	}

	public static final StreamCodec<ByteBuf, IzleyiciPayload> CODEC = StreamCodec.of(IzleyiciPayload::yaz, IzleyiciPayload::oku);

	private static void yaz(ByteBuf b, IzleyiciPayload p) {
		b.writeByte(p.gorus);
		VarInt.write(b, p.kamera + 1);
		VarInt.write(b, Math.max(0, p.maviAltin));
		VarInt.write(b, Math.max(0, p.kirmiziAltin));
		VarInt.write(b, p.oyuncular.size());
		for (Oyuncu o : p.oyuncular) {
			b.writeByte(o.takim);
			VarInt.write(b, o.id);
			ByteBufCodecs.STRING_UTF8.encode(b, o.ad);
			ByteBufCodecs.STRING_UTF8.encode(b, o.sampiyon);
			b.writeByte(o.seviye);
			b.writeByte(o.can);
			b.writeByte(o.kaynak);
			b.writeByte(o.kaynakTur);
			b.writeShort(o.ulti);
			b.writeShort(o.ultiToplam);
			ByteBufCodecs.STRING_UTF8.encode(b, o.buyu1);
			b.writeShort(o.buyu1Kalan);
			b.writeShort(o.buyu1Toplam);
			ByteBufCodecs.STRING_UTF8.encode(b, o.buyu2);
			b.writeShort(o.buyu2Kalan);
			b.writeShort(o.buyu2Toplam);
			b.writeShort(o.dogma);
		}
	}

	private static IzleyiciPayload oku(ByteBuf b) {
		byte gorus = b.readByte();
		int kamera = VarInt.read(b) - 1;
		int mavi = VarInt.read(b), kirmizi = VarInt.read(b);
		int n = VarInt.read(b);
		List<Oyuncu> l = new ArrayList<>(Math.min(n, 64));
		for (int i = 0; i < n; i++) {
			l.add(new Oyuncu(b.readByte(), VarInt.read(b), ByteBufCodecs.STRING_UTF8.decode(b), ByteBufCodecs.STRING_UTF8.decode(b),
					b.readByte(), b.readByte(), b.readByte(), b.readByte(), b.readShort(), b.readShort(),
					ByteBufCodecs.STRING_UTF8.decode(b), b.readShort(), b.readShort(),
					ByteBufCodecs.STRING_UTF8.decode(b), b.readShort(), b.readShort(), b.readShort()));
		}
		return new IzleyiciPayload(gorus, kamera, mavi, kirmizi, l);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
