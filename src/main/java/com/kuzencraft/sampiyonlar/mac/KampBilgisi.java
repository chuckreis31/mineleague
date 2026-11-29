package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.KampPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Minimapteki orman kampları (LoL): sıradan kamplar sarı nokta, Mavi Bekçi / Kızıl Dikenli kendi renginde güçlendirme
 * işareti, ejderha ve Baron çukuru epik işaret. Durum (canavarlar kampta mı) <b>takım başına</b> tutulur ve savaş sisine
 * uyar (rakip ormancının yeri ele verilmesin):
 * <ul>
 *   <li>Kamp takımın görüşündeyse ({@link Sis#noktaGoruyor}) takım gerçek durumu bilir.</li>
 *   <li>Görüş yokken takım en son gördüğü durumu görür. Yalnız yeniden doğma zamanını bildiği kamp (kendi temizlediği,
 *       ölürken gördüğü ya da maç başındaki ilk doğuş) o zaman gelince kendiliğinden "dolu" olur.</li>
 *   <li>Kendi takımının temizlediği kamp her zaman bilinir ({@link #temizlendi}).</li>
 *   <li>Epik canavarların doğuşu ve ölümü herkese duyurulur ({@link Epikler}): epik işaretler her zaman günceldir.</li>
 * </ul>
 * Paket ({@link KampPayload}) oyuncu başına yalnız bildiği liste değişince gider.
 */
public final class KampBilgisi {
	/** Takımın bildiği: kamp kampta mı, bildiği yeniden doğma tick'i (-1 bilmiyor). Dizin {@link Orman#kamplar()} sırası. */
	private static final class Bilgi {
		boolean[] canli = new boolean[0];
		int[] dogma = new int[0];
		/** Bir önceki güncellemede görüşte miydi (ölürken görüldü mü ayırt etmek için). */
		boolean[] gordu = new boolean[0];
	}

	private static final Map<String, Bilgi> TAKIMLAR = new HashMap<>();
	/** Oyuncuya en son giden liste (yeniden bağlanan oyuncunun yeni ServerPlayer'ı listede olmaz: ona yeniden gider). */
	private static final Map<ServerPlayer, List<KampPayload.Kamp>> GIDEN = new WeakHashMap<>();

	private KampBilgisi() {}

	/** Maç başı / sonu: bilgiler unutulur. */
	public static void sifirla() {
		TAKIMLAR.clear();
		GIDEN.clear();
	}

	private static Bilgi bilgi(String takim, int n) {
		Bilgi b = TAKIMLAR.computeIfAbsent(takim, t -> new Bilgi());
		if (b.canli.length != n) {
			// Kamplar yeni kuruldu: hepsi boş, ilk doğuş zamanı herkesçe bilinir (LoL'de ilk doğuş sayacı herkese görünür)
			b.canli = new boolean[n];
			b.dogma = new int[n];
			b.gordu = new boolean[n];
			List<Orman.Kamp> l = Orman.kamplar();
			for (int i = 0; i < n; i++) {
				Orman.Kamp k = l.get(i);
				b.canli[i] = k.dogacak() < 0 && !k.uyeler().isEmpty();
				b.dogma[i] = k.dogacak();
			}
		}
		return b;
	}

	/** Kampın gerçek durumu: canavarlardan biri yaşıyor mu. */
	private static boolean gercek(Orman.Kamp k) {
		if (k.dogacak() >= 0) return false;
		for (OrmanCanavari c : k.uyeler()) if (c.isAlive()) return true;
		return false;
	}

	/** Kampın son canavarı öldü ({@link Orman#oldu}): öldürenin takımı kampı boş ve yeniden doğma zamanını bilir. */
	static void temizlendi(Orman.Kamp k, String takim) {
		if (takim == null) return;
		int i = Orman.kamplar().indexOf(k);
		if (i < 0) return;
		Bilgi b = bilgi(takim, Orman.kamplar().size());
		b.canli[i] = false;
		b.dogma[i] = k.dogacak();
	}

	/** Bilgileri görüşe göre güncelle (yarım saniyede bir, minimapten önce). */
	static void guncelle(MinecraftServer server) {
		List<Orman.Kamp> l = Orman.kamplar();
		ServerLevel level = VadiNoktalari.seviye(server);
		int simdi = Mac.oyunSuresi();
		for (String takim : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			Bilgi b = bilgi(takim, l.size());
			for (int i = 0; i < l.size(); i++) {
				Orman.Kamp k = l.get(i);
				boolean g = gercek(k);
				boolean gorus = Sis.noktaGoruyor(takim, level, k.merkez);
				if (gorus) {
					// Gözümüzün önünde öldü: yeniden doğma zamanı bilinir. Sisteyken temizlenmiş bulunduysa bilinmez (ne zaman
					// temizlendiği rakip ormancının yerini verir).
					if (g) b.dogma[i] = -1;
					else if (b.canli[i]) b.dogma[i] = b.gordu[i] ? k.dogacak() : -1;
					b.canli[i] = g;
				} else if (!b.canli[i] && b.dogma[i] >= 0 && simdi >= b.dogma[i]) {
					b.canli[i] = true; // bilinen doğma zamanı geldi
					b.dogma[i] = -1;
				}
				b.gordu[i] = gorus;
			}
		}
	}

	/** Takımın bildiği kamp listesi (epikler dahil). */
	public static List<KampPayload.Kamp> liste(String takim) {
		List<Orman.Kamp> l = Orman.kamplar();
		Bilgi b = bilgi(takim, l.size());
		List<KampPayload.Kamp> r = new ArrayList<>(l.size() + 2);
		for (int i = 0; i < l.size(); i++) {
			Orman.Kamp k = l.get(i);
			byte tur = switch (k.tur) {
				case "mavi_bekci" -> KampPayload.MAVI_GUC;
				case "kizil_diken" -> KampPayload.KIRMIZI_GUC;
				default -> KampPayload.KAMP;
			};
			r.add(kamp(tur, k.merkez, b.canli[i]));
		}
		if (Epikler.ejderYeri() != null) r.add(kamp(KampPayload.EJDER, Epikler.ejderYeri(), canli(Epikler.ejder())));
		if (Epikler.baronYeri() != null) {
			boolean v = canli(Epikler.baron()) || canli(Gozcu.gozcu());
			for (EpikCanavar c : Larvalar.larvalar()) v |= canli(c);
			r.add(kamp(KampPayload.BARON, Epikler.baronYeri(), v));
		}
		r.addAll(Gozetleme.kamplar(takim)); // gözetleme noktaları, takımın bildiği sahiple (hep listenin sonunda)
		return r;
	}

	private static boolean canli(LivingEntity e) {
		return e != null && e.isAlive() && !e.isRemoved();
	}

	private static KampPayload.Kamp kamp(byte tur, Vec3 v, boolean canli) {
		return new KampPayload.Kamp(tur, (int) Math.round(v.x), (int) Math.round(v.z), canli);
	}

	/** Testler için: takım bu kampı (Orman.kamplar() dizini) dolu biliyor mu. */
	public static boolean biliyorCanli(String takim, int i) {
		return bilgi(takim, Orman.kamplar().size()).canli[i];
	}

	/** Değişen listeleri oyunculara gönder ({@link Minimap#gonder}). */
	static void gonder(MinecraftServer server, List<ServerPlayer> oyuncular) {
		guncelle(server);
		Map<String, List<KampPayload.Kamp>> listeler = new HashMap<>();
		for (ServerPlayer p : oyuncular) {
			String t = Takimlar.takimi(p);
			if (t == null || !ServerPlayNetworking.canSend(p, KampPayload.TYPE)) continue;
			List<KampPayload.Kamp> l = listeler.computeIfAbsent(t, KampBilgisi::liste);
			if (l.equals(GIDEN.get(p))) continue;
			GIDEN.put(p, l);
			ServerPlayNetworking.send(p, new KampPayload(l));
		}
	}

	/**
	 * İzleyicilere kamp listesi: tam görüşlü izleyiciye ({@link Sis#serbestGorur}) gerçek durum; diğerlerine yalnız iki takımın
	 * da bildiği (kamp boş = iki takım da boş biliyor), izleyen arkadaşına bilgi sızdırmasın.
	 */
	static void izleyicilere(MinecraftServer server, List<ServerPlayer> izleyiciler) {
		if (izleyiciler.isEmpty()) return;
		List<KampPayload.Kamp> mavi = liste(Takimlar.MAVI), kirmizi = liste(Takimlar.KIRMIZI), ortak = new ArrayList<>(mavi.size());
		for (int i = 0; i < mavi.size() && i < kirmizi.size(); i++) {
			KampPayload.Kamp m = mavi.get(i);
			ortak.add(KampPayload.gozetleme(m.tur()) ? Gozetleme.ortak(m, kirmizi.get(i))
					: new KampPayload.Kamp(m.tur(), m.x(), m.z(), m.canli() || kirmizi.get(i).canli()));
		}
		List<KampPayload.Kamp> tam = null;
		for (ServerPlayer p : izleyiciler) {
			if (!ServerPlayNetworking.canSend(p, KampPayload.TYPE)) continue;
			List<KampPayload.Kamp> l = ortak;
			if (Sis.serbestGorur(p)) {
				if (tam == null) tam = gercekListe(mavi);
				l = tam;
			}
			if (l.equals(GIDEN.get(p))) continue;
			GIDEN.put(p, l);
			ServerPlayNetworking.send(p, new KampPayload(l));
		}
	}

	/** Kampların gerçek durumu (ormandakiler; epikler zaten takım listesinde gerçek). */
	private static List<KampPayload.Kamp> gercekListe(List<KampPayload.Kamp> takimin) {
		List<Orman.Kamp> l = Orman.kamplar();
		List<KampPayload.Kamp> r = new ArrayList<>(takimin);
		for (int i = 0; i < l.size() && i < r.size(); i++) {
			KampPayload.Kamp k = r.get(i);
			r.set(i, new KampPayload.Kamp(k.tur(), k.x(), k.z(), gercek(l.get(i))));
		}
		r.removeIf(k -> KampPayload.gozetleme(k.tur()));
		r.addAll(Gozetleme.gercek());
		return r;
	}

	/** Maç bitti: istemcideki kampları temizle. */
	static void temizle(MinecraftServer server) {
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			if (ServerPlayNetworking.canSend(p, KampPayload.TYPE)) ServerPlayNetworking.send(p, KampPayload.BOS);
		}
		sifirla();
	}
}
