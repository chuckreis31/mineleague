package com.kuzencraft.sampiyonlar.stat;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.OyuncuCikisi;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.mac.DestekGorevi;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.network.DegisinceGonder;
import com.kuzencraft.sampiyonlar.network.SonVurusPayload;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/**
 * Son vuruş göstergesi (LoL V26.05 "Last Hit Assist"): minyonun canı yerel oyuncunun bir düz vuruşuyla ölecek kadar inince
 * çubuğu beyaza döner. Hesap sunucuda, çünkü hasar hattı ({@link Hasar#sonMiktar}: minyon zırhı, ölümcüllük / zırh delme,
 * hasar azaltmaları, Baron Eli, rün/eşya çarpanları) istemcide yok. Sunucu oyuncu başına {@link #ARALIK} tick'te bir yakındaki
 * görülen rakip minyonlara düz vuruş hasarını gönderir, yalnız değişince ({@link DegisinceGonder}); istemci
 * ({@code client/efekt/SonVurusGostergesi}) canla karşılaştırır, böylece can düştüğü an gösterge gecikmesiz yanar.
 * <p>
 * LoL kuralı (wiki Minion "Last Hit Indicator"): yalnız minyonlar (süper minyon ve orman canavarı yok); kalıcı isabet hasarı
 * (eşyaların {@code isabet} stat'ı) ve destek eşyasının minyon infaz eşiği dahil; geçici güçlendirmeler (şampiyonun
 * "sonraki vuruş" çarpanı, Işık Kalkanı Vuruşu) ve kritik dahil değil. {@code Champion.saldiriCarpani} çağrılmaz: bazı
 * şampiyonlarda durum değiştirir (hazır vuruşu harcar).
 * <p>
 * Sis (hile önlemi): yalnız izleyenin istemcisine zaten giden ({@link Sis#izleyenAlir}) ve hedef alabildiği
 * ({@link OtomatikSaldiri#hedefOlabilir}) minyonlar listeye girer.
 */
public final class SonVurus {
	private static final JsonObject AYAR = BirimGorunumu.ayar().getAsJsonObject("sonVurus");
	/** Gönderme aralığı (tick). */
	public static final int ARALIK = AYAR.get("aralik").getAsInt();
	/** Bu uzaklıktan (blok) ötedeki minyonlar listeye girmez. */
	public static final double MENZIL = AYAR.get("menzil").getAsDouble();
	/** Hasar bu adıma aşağı yuvarlanır (küçük oynamalar paket doğurmasın; gösterge öldürmeyeni göstermesin). */
	private static final double ADIM = AYAR.get("hasarAdimi").getAsDouble();
	private static final int EN_COK = 256;

	private static final DegisinceGonder GIDEN = new DegisinceGonder();
	/** Son giden liste boş olan oyuncular (boş liste bir kez gider; minyonsuz dünyada paket yok: sessiz mod). */
	private static final Set<ServerPlayer> BOS = Collections.newSetFromMap(new WeakHashMap<>());

	private SonVurus() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(sv -> {
			if (sv.getTickCount() % ARALIK == 1) gonder(sv);
		});
		OyuncuCikisi.dinle("son vuruş", SonVurus::unut);
	}

	/** Herkese (değiştiyse) kendi listesini gönder. */
	public static void gonder(MinecraftServer sv) {
		int simdi = sv.getTickCount();
		for (ServerPlayer o : sv.getPlayerList().getPlayers()) {
			if (!ServerPlayNetworking.canSend(o, SonVurusPayload.TYPE)) continue;
			SonVurusPayload p = paket(o);
			if (p.satirlar().isEmpty()) {
				if (!BOS.add(o)) continue;
				GIDEN.unut(o);
			} else {
				BOS.remove(o);
				if (!GIDEN.gerekli(o, p, simdi)) continue;
			}
			ServerPlayNetworking.send(o, p);
		}
	}

	/** Bu oyuncuya gidecek paket (sis süzülmüş, kimliğe göre sıralı); şampiyonu yoksa boş. */
	public static SonVurusPayload paket(ServerPlayer o) {
		PlayerState s = AbilityManager.durum(o);
		if (s == null || s.statlar == null || !o.isAlive() || o.isSpectator()) return new SonVurusPayload(0, List.of());
		List<SonVurusPayload.Satir> l = new ArrayList<>();
		for (Minyon m : o.level().getEntitiesOfClass(Minyon.class, o.getBoundingBox().inflate(MENZIL), x -> hedef(o, x))) {
			if (m.distanceToSqr(o) > MENZIL * MENZIL) continue;
			double h = Math.floor(duzVurus(o, s, m) / ADIM) * ADIM;
			l.add(new SonVurusPayload.Satir(m.getId(), (float) h));
		}
		if (l.size() > EN_COK) {
			l.sort(Comparator.comparingDouble(r -> o.level().getEntity(r.kimlik()).distanceToSqr(o)));
			l = new ArrayList<>(l.subList(0, EN_COK));
		}
		l.sort(Comparator.comparingInt(SonVurusPayload.Satir::kimlik));
		double infaz = l.isEmpty() ? 0 : DestekGorevi.minyonInfazEsigi(o);
		return new SonVurusPayload((float) infaz, l);
	}

	/** Gösterge bu minyonda olabilir mi: süper olmayan, izleyene giden ve hedef alınabilen rakip minyon. */
	static boolean hedef(ServerPlayer o, Minyon m) {
		return m.isAlive() && m.tur() != Minyon.Tur.SUPER && !m.isInvisibleTo(o) && Sis.izleyenAlir(o, m)
				&& OtomatikSaldiri.hedefOlabilir(o, m);
	}

	/**
	 * Oyuncunun düz vuruşunun bu hedefe son hasarı (Minecraft canı; kritiksiz, geçici güçlendirmesiz): SG + kalıcı isabet
	 * hasarı, {@link Hasar#sonMiktar}'dan (direnç, delme, azaltma, çarpanlar) geçmiş. Durum değiştirmez.
	 */
	public static double duzVurus(ServerPlayer o, PlayerState s, LivingEntity hedef) {
		Statlar st = s.statlar;
		return Hasar.sonMiktar(o, hedef, st.ad() + st.bonus("isabet"), Hasar.Tur.FIZIKSEL);
	}

	/** Oyuncunun kaydını unut (çıkış; sonraki gönderim tam). */
	public static void unut(ServerPlayer p) {
		GIDEN.unut(p);
		BOS.remove(p);
	}

	/** Bütün kayıtlar (maç başı/sonu, test sıfırlama): sonraki gönderim herkese tam. */
	public static void temizle() {
		GIDEN.temizle();
		BOS.clear();
	}

	static { MacDurumu.kaydet("SonVurus", SonVurus::temizle); } // sıfırlama defteri
}
