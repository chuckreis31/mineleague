package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.OtomatikSaldiri;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Hedefe sıçrayan normal vuruş (LoL Rengar'ın Görünmez Yırtıcı'sı): vuruş menzili büyür, vuruş başlayınca birim hedefe atılır
 * ve varınca vurur. Şampiyon bunu {@code uzakSaldiri} true + {@code ozelUzakSaldiri} içinden çağırır; isabet
 * {@link OtomatikSaldiri#saldiriIsabeti} ile yakın vuruş gibi işler (eşya isabet etkileri, şampiyonun {@code saldiriIsabet}'i).
 * Atılma kesilir ya da hedef ölür/hedef alınamaz olursa vuruş olmaz (LoL: sıçrama kesilince vuruş gitmez).
 * <p>Köklü / yere bağlı birim sıçrayamaz: menzili büyütmeden önce {@link #sicrayabilir} sorulur.
 */
public final class SicramaVurusu {
	private SicramaVurusu() {}

	/** Birim şu an sıçrayabilir mi (kök, yere bağlama: {@link AtilmaEngeli#hareketEngeli})? */
	public static boolean sicrayabilir(LivingEntity e) {
		return AtilmaEngeli.hareketEngeli(e) == null;
	}

	/**
	 * Sıçramayı başlatır. @param hiz blok/tick @param inince isabetten sonra (hedef vurulduysa) çağrılır, null olabilir
	 * @return başladı mı (başlamadıysa vuruş da yok)
	 */
	public static boolean baslat(ServerPlayer p, LivingEntity hedef, double hiz, double hasar, Hasar.Tur tur, boolean kritik,
			Consumer<LivingEntity> inince) {
		if (!sicrayabilir(p)) return false;
		int maks = (int) Math.ceil(p.distanceTo(hedef) / Math.max(0.1, hiz)) + 8;
		return Hareket.atil(p, hedef, hiz, maks, k -> {
			if (!p.isAlive() || !OtomatikSaldiri.hedefOlabilir(p, hedef)) return;
			OtomatikSaldiri.saldiriIsabeti(p, hedef, hasar, tur, kritik, true);
			if (inince != null) inince.accept(hedef);
		}, null);
	}
}
