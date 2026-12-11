package com.kuzencraft.sampiyonlar.network;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sunucu → istemci: maçtaki altın ve eşya yuvaları (dükkan ekranı ve eşya çubuğu için).
 * geriAlinabilir: dükkânda geri alınacak son işlem var mı (Geri al düğmesi).
 * beklemeler / toplamBeklemeler: yuva başına etkin eşyanın kalan ve toplam bekleme süresi (tick; hazırsa 0).
 * yavru: orman yavrusunun ödül (treat) sayısı ve son evrimde tüketildi mi (LoL eşyanın üstünde yük gösterir; tüketilmiş
 * yavrunun tek yavru sınırı sürer, dükkân ekranı bunu bilmeli).
 * hedef: hedef eşya (dükkânda sağ çift tık; "" yok): HUD'da küçük ikon, tek tuşla sıradaki parçası alınır.
 */
public record EnvanterPayload(boolean mac, int altin, List<String> esyalar, List<Integer> adetler, boolean dukkanda,
		String totem, int totemSarj, int totemDolum, List<Integer> beklemeler, List<Integer> toplamBeklemeler, boolean geriAlinabilir,
		Yavru yavru, String hedef, String rolTamam) implements CustomPacketPayload {
	public static final EnvanterPayload BOS = new EnvanterPayload(false, 0, List.of(), List.of(), false, "", 0, 0, List.of(), List.of(), false, Yavru.YOK, "", "");

	public EnvanterPayload(boolean mac, int altin, List<String> esyalar, List<Integer> adetler, boolean dukkanda,
			String totem, int totemSarj, int totemDolum, List<Integer> beklemeler, List<Integer> toplamBeklemeler, boolean geriAlinabilir,
			Yavru yavru, String hedef) {
		this(mac, altin, esyalar, adetler, dukkanda, totem, totemSarj, totemDolum, beklemeler, toplamBeklemeler, geriAlinabilir, yavru, hedef, "");
	}

	/** Orman yavrusu: ödül sayısı (yavru yoksa -1) ve son evrimde tüketildi mi. */
	public record Yavru(int odul, boolean tuketildi) {
		public static final Yavru YOK = new Yavru(-1, false);
		public static final StreamCodec<ByteBuf, Yavru> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, y -> y.odul() + 1, // -1 VAR_INT'te 5 bayt olmasın
				ByteBufCodecs.BOOL, Yavru::tuketildi,
				(o, t) -> new Yavru(o - 1, t));
	}
	public static final Type<EnvanterPayload> TYPE = new Type<>(Sampiyonlar.id("envanter"));
	public static final StreamCodec<ByteBuf, EnvanterPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, EnvanterPayload::mac,
			ByteBufCodecs.VAR_INT, EnvanterPayload::altin,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(16)), EnvanterPayload::esyalar,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), EnvanterPayload::adetler,
			ByteBufCodecs.BOOL, EnvanterPayload::dukkanda,
			ByteBufCodecs.STRING_UTF8, EnvanterPayload::totem,
			ByteBufCodecs.VAR_INT, EnvanterPayload::totemSarj,
			ByteBufCodecs.VAR_INT, EnvanterPayload::totemDolum,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), EnvanterPayload::beklemeler,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(16)), EnvanterPayload::toplamBeklemeler,
			ByteBufCodecs.BOOL, EnvanterPayload::geriAlinabilir,
			Yavru.CODEC, EnvanterPayload::yavru,
			ByteBufCodecs.STRING_UTF8, EnvanterPayload::hedef,
			ByteBufCodecs.STRING_UTF8, EnvanterPayload::rolTamam,
			EnvanterPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
