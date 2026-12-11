package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.MacDurumu;
import com.kuzencraft.sampiyonlar.network.HaritaHedefPayload;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Evrensel (harita boyu) hedefli yetenek ve eşyalar: <b>hedefi oyuncu seçer</b> (22 Kasım geri bildirimi: "rastgele bir yere
 * gidiyor"). Maçta gerçek oyuncu tuşa basınca seçim açılır (nokta: harita; dost: portreler; hızlı atışta
 * nişandaki dost ekransız), seçilen hedefle yetenek bütün kapılardan ({@link AbilityManager#useAbility})
 * yeniden geçer; vazgeçilirse bedel ve bekleme yok. Şampiyon {@link Champion#haritaHedefi} bildirir; hedefi {@link #dost} /
 * {@link #nokta} ile okur. Botlar ve maç dışı denemeler nişangahı kullanır (bot dostu {@link #secili} ile verir).
 */
public final class HaritaHedefi {
	private HaritaHedefi() {}

	public enum Tur {
		YOK,
		/** Dost şampiyon, menzil sınırsız: portreden ({@code client/DostSecimEkrani}) ya da hızlı atışta nişandan. */
		DOST,
		/** Haritada zemin noktası (menzil = yeteneğin nişan menzili). */
		NOKTA
	}

	private record Secim(@Nullable ServerPlayer dost, @Nullable Vec3 nokta) {}

	/** Yalnız seçimle yapılan kullanım süresince dolu. */
	private static final Map<UUID, Secim> SECIM = new HashMap<>();

	/** Bu oyuncu evrensel hedefi haritadan mı seçer (maçta, gerçek oyuncu)? */
	public static boolean haritadan(ServerPlayer p) {
		return !(p instanceof FakePlayer) && Mac.asama() == Mac.Asama.OYUN && Mac.katilimciMi(p)
				&& ServerPlayNetworking.canSend(p, HaritaHedefPayload.TYPE);
	}

	/** Yetenek kapılardan geçti, hedef yok: seçim ekranını açtırır. @return açıldı (yetenek şimdilik kullanılmaz) */
	static boolean sor(ServerPlayer p, Champion c, int yuva) {
		Tur tur = c.haritaHedefi(yuva);
		if (tur == Tur.YOK || SECIM.containsKey(p.getUUID()) || !haritadan(p)) return false;
		Nisan n = c.nisan(yuva, (int[]) null);
		boolean nokta = tur == Tur.NOKTA;
		ServerPlayNetworking.send(p, new HaritaHedefPayload(HaritaHedefPayload.YETENEK, yuva, nokta, 0, 0, 0,
				nokta ? (float) n.menzil() : 0, nokta ? (float) n.genislik() : 0));
		return true;
	}

	/**
	 * Yeteneğin <b>ikinci basışı</b> haritadan nokta ister ({@link UzakIsinlanma}: önce açığa çıkarma, sonra yer seçimi).
	 * {@link #sor} yalnız ilk basışa bakar; seçilen nokta yeteneği yine {@link AbilityManager#useAbility} ile tekrar basar.
	 * @return açıldı
	 */
	static boolean sorNokta(ServerPlayer p, int yuva, double menzil, double yaricap) {
		if (SECIM.containsKey(p.getUUID()) || !haritadan(p)) return false;
		ServerPlayNetworking.send(p, new HaritaHedefPayload(HaritaHedefPayload.YETENEK, yuva, true, 0, 0, 0, (float) menzil, (float) yaricap));
		return true;
	}

	/** Harita boyu zemin hedefli eşya etkini (Kurtuluş). @return açıldı (eşya şimdilik kullanılmaz) */
	public static boolean sorEsya(ServerPlayer p, String esyaId, double menzil, double yaricap) {
		if (SECIM.containsKey(p.getUUID()) || !haritadan(p)) return false;
		Mac.Istatistik st = Mac.istatistik(p);
		int yuva = st == null ? -1 : st.esyalar.indexOf(esyaId);
		if (yuva < 0) return false;
		ServerPlayNetworking.send(p, new HaritaHedefPayload(HaritaHedefPayload.ESYA, yuva, true, 0, 0, 0, (float) menzil, (float) yaricap));
		return true;
	}

	/** İstemcinin seçtiği hedef (harita, portre ya da hızlı atış nişanı). */
	public static void secildi(ServerPlayer p, HaritaHedefPayload h) {
		if (!haritadan(p)) return;
		ServerPlayer dost = null;
		Vec3 nokta = null;
		if (h.nokta()) {
			if (!Float.isFinite(h.x()) || !Float.isFinite(h.z())) return;
			nokta = new Vec3(h.x(), 0, h.z());
		} else {
			if (!(p.level().getEntity(h.varlik()) instanceof ServerPlayer d) || !dostOlur(p, d)) {
				p.sendOverlayMessage(Component.translatable("sampiyonlar.harita_hedef.dost_olmaz"));
				return;
			}
			dost = d;
		}
		Secim s = new Secim(dost, nokta);
		if (h.kaynak() == HaritaHedefPayload.YETENEK) {
			secili(p, s, () -> AbilityManager.useAbility(p, new YetenekKullanPayload(h.yuva(), 0, 0)));
		} else if (h.kaynak() == HaritaHedefPayload.ESYA) {
			secili(p, s, () -> {
				String hata = com.kuzencraft.sampiyonlar.mac.Dukkan.kullan(p, h.yuva());
				if (hata != null) p.sendOverlayMessage(com.kuzencraft.sampiyonlar.Ceviri.coz(hata));
			});
		}
	}

	private static boolean dostOlur(ServerPlayer p, ServerPlayer d) {
		return d != p && !d.isSpectator() && !Mac.oluMu(d) && Mac.katilimciMi(d) && KitleKontrol.dostMu(p, d);
	}

	/** Hedefi bilerek verilen kullanım (bot, test): {@code is} boyunca seçili dost budur. */
	public static void secili(ServerPlayer p, ServerPlayer dost, Runnable is) {
		secili(p, new Secim(dost, null), is);
	}

	/** Haritadan nokta seçilmiş gibi kullanım (bot: Kart Falcısı'nın Yol Falı ışınlanması): {@code is} boyunca seçili nokta budur. */
	public static void seciliNokta(ServerPlayer p, Vec3 nokta, Runnable is) {
		secili(p, new Secim(null, nokta), is);
	}

	private static void secili(ServerPlayer p, Secim s, Runnable is) {
		SECIM.put(p.getUUID(), s);
		try {
			is.run();
		} finally {
			SECIM.remove(p.getUUID());
		}
	}

	/** Seçilen dost şampiyon (seçim yoksa null). */
	public static @Nullable ServerPlayer dost(ServerPlayer p) {
		Secim s = SECIM.get(p.getUUID());
		return s == null || s.dost() == null || !dostOlur(p, s.dost()) ? null : s.dost();
	}

	/** Haritadan nokta seçildi mi ({@link #nokta} null dönse de nişangaha düşülmez). */
	public static boolean noktaSecildi(ServerPlayer p) {
		Secim s = SECIM.get(p.getUUID());
		return s != null && s.nokta() != null;
	}

	/** Seçilen noktanın yürünür zemini; menzil ya da Vadi dışıysa uyarıp null. */
	public static @Nullable Vec3 nokta(ServerPlayer p, double menzil) {
		Secim s = SECIM.get(p.getUUID());
		if (s == null || s.nokta() == null) return null;
		Vec3 n = s.nokta();
		if (Math.hypot(n.x - p.getX(), n.z - p.getZ()) > menzil + 0.5) { // 0,5: harita pikseli payı
			p.sendOverlayMessage(Component.translatable("sampiyonlar.harita_hedef.menzil_disi"));
			return null;
		}
		return Hedefleme.haritaZemini(p.level(), n.x, p.getY(), n.z);
	}

	static {
		MacDurumu.kaydet("HaritaHedefi", SECIM::clear); // sıfırlama defteri
	}
}
