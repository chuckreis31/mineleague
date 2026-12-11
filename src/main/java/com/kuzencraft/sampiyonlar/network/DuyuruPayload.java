package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → herkes: maç duyurusu (LoL duyurucusu gibi; {@code mac.Duyurular}). İstemci ekranın üst ortasında kısa süreli
 * büyük başlık + öldüren/ölen portreleri gösterir ve vanilla seslerden kısa bir işaret çalar ({@code client.DuyuruHud}).
 *
 * @param tur      oldurme, idam, ilk_kan, coklu, seri, kapatma, ace, yapi, epik; spiker = başlıksız yalnız ses (ek = satır)
 * @param takim    duyurudan kazançlı çıkan takım (renk göreli: bakanın takımıysa mavi, değilse kırmızı)
 * @param olduren  öldürenin adı (yoksa boş)
 * @param oldurenSampiyon öldürenin şampiyon kimliği (portre; yoksa boş)
 * @param kurban   ölenin adı (yoksa boş)
 * @param kurbanSampiyon ölenin şampiyon kimliği (portre; yoksa boş)
 * @param sayi     çoklu öldürmede 2-5, seride seri uzunluğu, kapatmada kapatılan seri, yapıda 1 = maçın ilk kulesi
 * @param ek       yapı türü kimliği (yapi) ya da epik kimliği (epik: ejder, kadim, baron)
 * @param sure     başlığın ekranda kalma süresi (tick)
 */
public record DuyuruPayload(String tur, String takim, String olduren, String oldurenSampiyon, String kurban, String kurbanSampiyon,
		int sayi, String ek, int sure) implements CustomPacketPayload {
	public static final Type<DuyuruPayload> TYPE = new Type<>(Sampiyonlar.id("duyuru"));
	public static final StreamCodec<ByteBuf, DuyuruPayload> CODEC = StreamCodec.of((buf, p) -> {
		ByteBufCodecs.STRING_UTF8.encode(buf, p.tur);
		ByteBufCodecs.STRING_UTF8.encode(buf, p.takim);
		ByteBufCodecs.STRING_UTF8.encode(buf, p.olduren);
		ByteBufCodecs.STRING_UTF8.encode(buf, p.oldurenSampiyon);
		ByteBufCodecs.STRING_UTF8.encode(buf, p.kurban);
		ByteBufCodecs.STRING_UTF8.encode(buf, p.kurbanSampiyon);
		ByteBufCodecs.VAR_INT.encode(buf, p.sayi);
		ByteBufCodecs.STRING_UTF8.encode(buf, p.ek);
		ByteBufCodecs.VAR_INT.encode(buf, p.sure);
	}, buf -> new DuyuruPayload(ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
			ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf),
			ByteBufCodecs.VAR_INT.decode(buf), ByteBufCodecs.STRING_UTF8.decode(buf), ByteBufCodecs.VAR_INT.decode(buf)));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
