package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Mac.Istatistik;
import com.kuzencraft.sampiyonlar.network.EnvanterPayload;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Ekonomi (LoL): başlangıç 500 altın, 1:05'ten itibaren 10 sn'de 20.4 pasif altın, şampiyon öldürme (300 → 18. seviyede 420,
 * ilk kan +100, asistçilere ödülün yarısı bölünür), dükkan ve eşyalar ({@code lol_degerleri.json → ekonomi}).
 * <ul>
 *   <li>Alışveriş yalnızca kendi üssündeki fıskiyede ya da ölüyken.</li>
 *   <li>Tarif: sahip olunan parçalar (iç içe) düşülür ve tüketilir; fiyat = toplam − parçaların toplamı.</li>
 *   <li>6 yuva; en fazla bir çizme; iksir 5'e kadar üst üste. Satış %70 (başlangıç eşyaları ve iksir %40).</li>
 *   <li>Eşya istatistikleri şampiyona {@code "esya"} anahtarıyla kalıcı bonus olarak eklenir.</li>
 * </ul>
 */
public final class Dukkan {
	/** Statlar'daki eşya bonus anahtarları (hepsi her güncellemede yazılır; satılınca sıfırlansın). */
	private static final String[] STATLAR = {"can", "mana", "ad", "ap", "zirh", "buyuDirenci", "saldiriHizi", "hareketDuz", "hareket",
			"yetenekHizi", "canYenilemeYuzde", "manaYenilemeYuzde", "canCalma", "tumCanCalma", "isabet", "buyuDelme", "otomatikAzaltma",
			"kritik", "kritikHasari", "sebat", "yavaslamaDirenci", "yuzdeBuyuDelme", "apCarpan", "bonusAdCarpan", "iyilesmeGucu", "iyilestirmeGucu",
			"ultiYetenekHizi", "canYenilemeDuz", "sihirdarBuyuHizi", "yuzdeZirhDelme", "olumculluk"};

	/** Süren iksir: kalan tick ve tick başına iyileşme (Can İksiri, Doldurulabilir İksir). */
	private record Iksir(UUID oyuncu, int kalan, double tickBasi) {}

	private static final List<Iksir> IKSIRLER = new ArrayList<>();

	/**
	 * Geri al (LoL "Undo"): oyuncu başına son satın alma/satma işlemleri. Kayıt = işlemden önceki yuvalar + işlemin altın farkı
	 * (geri alınca fark ters çevrilir: satın alma tam fiyat iade, satış geri gelir; rün geri ödemesi de). LoL wiki (Shop → Undo):
	 * dükkân alanından çıkınca, savaşa girince (hasar alma/verme), eşya etkini ya da tüketim kullanınca, eşya dönüşünce silinir.
	 */
	private record Islem(int altinFarki, String[] esyalar, int[] adetler) {}

	private static final Map<UUID, java.util.ArrayDeque<Islem>> GECMIS = new HashMap<>();
	/** Geçmiş en fazla bu kadar işlem tutar (eskiler düşer). */
	private static final int GECMIS_SINIRI = 30;
	/**
	 * ARAM (General Rules): dükkân alanından çıkan ya da savaşa giren oyuncunun dükkânı kilitlenir, yalnız ölünce açılır.
	 * Kilitli oyuncular burada; klasikte hep boş.
	 */
	private static final java.util.Set<UUID> ARAM_KILIDI = new java.util.HashSet<>();
	/** Hedef eşya (oyuncu başına; dükkânda sağ çift tık): tek tuşla sıradaki parçası alınır, tamamlanınca kalkar. */
	private static final Map<UUID, String> HEDEF = new HashMap<>();
	private static boolean ilkKan;
	/** Testler için: pasif altın kapalı (altın ölçümleri karışmasın). */
	public static boolean pasifAltinKapali;

	private Dukkan() {}

	/** Savaşa girme (hasar alma ya da hasar verme) geri alma geçmişini siler (LoL). */
	static void init() {
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DAMAGE.register((hedef, kaynak, ilk, alinan, engellendi) -> {
			if (GECMIS.isEmpty() || alinan <= 0) return;
			if (hedef instanceof ServerPlayer p) GECMIS.remove(p.getUUID());
			if (kaynak.getEntity() instanceof ServerPlayer v) GECMIS.remove(v.getUUID());
		});
	}

	private static JsonObject eko() {
		return LolVeri.ekonomi();
	}

	public static int yuvaSayisi() {
		return eko().get("yuvaSayisi").getAsInt();
	}

	/** Görev yuvasının dizini (Alt rol görevi: çizme yuvası): eşya yuvalarından hemen sonra, totemden önce. */
	public static int gorevYuvasi() {
		return yuvaSayisi();
	}

	/** Oyuncunun eşya taşıyan yuva sayısı: {@link #yuvaSayisi()}; görev yuvası açıksa bir fazlası (o yuva yalnız çizme alır). */
	public static int yuvaSayisi(Istatistik s) {
		return yuvaSayisi() + (s != null && s.gorevYuvasi ? 1 : 0);
	}

	/** Eşya bu yuvaya konabilir mi? Görev yuvası yalnız çizme alır (wiki Role Quests: "reserved for any equipped Boots item"). */
	static boolean yuvayaUyar(int yuva, String id) {
		return yuva < yuvaSayisi() || cizmeMi(id);
	}

	/**
	 * Alt rol görevi tamamlandı (wiki Role Quests → Bot Lane: <i>"The Role Quest slot is now reserved for any equipped Boots item. Any
	 * Boots item in the inventory at the time of quest completion will be moved to this slot."</i>): görev yuvası açılır, eldeki
	 * çizme oraya taşınır; sonradan alınan çizme de oraya gider ({@link #satinAl}, {@link #bedavaVer}). Geri alma geçmişi silinir:
	 * eski anlık görüntü çizmeyi eski yuvasına geri koyardı.
	 */
	public static void gorevYuvasiAc(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		if (s == null || s.gorevYuvasi) return;
		s.gorevYuvasi = true;
		int g = gorevYuvasi();
		boolean tasindi = false;
		for (int i = 0; i < yuvaSayisi() && !tasindi; i++) {
			if (!cizmeMi(s.esyalar.get(i))) continue;
			s.esyalar.set(g, s.esyalar.get(i));
			s.adetler[g] = s.adetler[i];
			s.esyalar.set(i, "");
			s.adetler[i] = 0;
			tasindi = true;
		}
		GECMIS.remove(p.getUUID());
		statlariUygula(p);
		p.sendSystemMessage(Component.translatable(tasindi ? "sampiyonlar.gorev.cizme_tasindi" : "sampiyonlar.gorev.cizme_yuvasi").withStyle(ChatFormatting.GOLD));
		gonder(p);
	}

	// --- Maç başı / sonu / tick --------------------------------------------------------------------------

	static void macBasi(Istatistik s) {
		s.altin = eko().get("baslangicAltini").getAsInt();
		s.altinKesir = 0;
		s.gorevYuvasi = false;
		for (int i = 0; i < s.esyalar.size(); i++) s.esyalar.set(i, "");
		java.util.Arrays.fill(s.adetler, 0);
		Totemler.macBasi(s);
		Odul.macBasi(s);
		GECMIS.clear();
		HEDEF.clear();
		ARAM_KILIDI.clear();
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.sifirla();
	}

	static void sifirla() {
		IKSIRLER.clear();
		ARAM_KILIDI.clear();
		GECMIS.clear();
		HEDEF.clear();
		ilkKan = false;
		Totemler.sifirla();
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.sifirla();
	}

	/** Maç bitince eşya bonuslarını kaldır. */
	public static void bonuslariTemizle(Statlar st) {
		for (String k : STATLAR) {
			st.kaliciAyarla(k, "esya", 0);
			st.kaliciAyarla(k, "karisim", 0); // Karışımlar (maç sonunda kalmasın)
		}
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.statlariTemizle(st);
		RolGorevi.statlariTemizle(st); // Orta görevi +%8 SG/YG, Orman görevi hızı
	}

	static void tick(MinecraftServer server, int oyunTick) {
		// Pasif altın: yarım saniyede bir (LoL gibi), 1:05'ten sonra
		double bas = eko().get("pasifAltinBaslangic").getAsDouble() * 20;
		if (!pasifAltinKapali && oyunTick >= bas && oyunTick % 10 == 0) {
			double yarimSn = eko().get("pasifAltin").getAsDouble() / (eko().get("pasifAltinAraligi").getAsDouble() * 2);
			// Çevrimdışı (düşmüş) oyuncu da alır (LoL)
			for (Istatistik s : Mac.istatistikler()) {
				s.altinKesir += yarimSn;
				int tam = (int) Math.floor(s.altinKesir);
				s.altin += tam;
				s.altinKesir -= tam;
			}
		}
		// İksirler: 15 sn boyunca eşit iyileşme
		for (Iterator<Iksir> it = IKSIRLER.iterator(); it.hasNext();) {
			Iksir i = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(i.oyuncu());
			if (p == null || !p.isAlive() || Mac.oluMu(p)) {
				it.remove();
				continue;
			}
			p.heal((float) i.tickBasi());
		}
		List<Iksir> kalan = new ArrayList<>();
		for (Iksir i : IKSIRLER) if (i.kalan() > 1) kalan.add(new Iksir(i.oyuncu(), i.kalan() - 1, i.tickBasi()));
		IKSIRLER.clear();
		IKSIRLER.addAll(kalan);
		Totemler.tick(server);
		DestekGorevi.tick(server, oyunTick);
		com.kuzencraft.sampiyonlar.stat.Karisimlar.tick(server);
		if (oyunTick % 10 == 5) {
			for (ServerPlayer p : Mac.katilimcilar(server)) {
				if (!GECMIS.isEmpty() && !dukkanda(p)) GECMIS.remove(p.getUUID()); // dükkân alanından çıktı (gönderim hemen aşağıda)
				if (dukkanda(p) && !Mac.oluMu(p)) {
					iksirleriDoldur(p); // Doldurulabilir İksir
					DestekGorevi.totemleriDoldur(p); // Destek görev eşyası totem şarjları
				}
				gonder(p);
			}
		}
	}

	// --- Dükkan ---------------------------------------------------------------------------------------------

	/** Alışveriş yapılabilir mi? (kendi fıskiyende ya da ölüyken) */
	public static boolean dukkanda(ServerPlayer p) {
		if (Mac.asama() != Mac.Asama.OYUN) return false;
		Istatistik s = Mac.istatistik(p);
		if (s == null) return false;
		if (Mac.oluMu(p)) {
			ARAM_KILIDI.remove(p.getUUID()); // ARAM: dükkân yalnız ölünce yeniden açılır
			return true;
		}
		if (MacModu.aram()) return aramDukkani(p, s);
		VadiNoktalari n = VadiNoktalari.get(p.level().getServer());
		if (!n.hazir()) return false;
		VadiNoktalari.Us us = n.us(s.takim);
		double dx = p.getX() - us.x, dz = p.getZ() - us.z;
		return Math.sqrt(dx * dx + dz * dz) <= Ayarlar.get().macFiskiyeYaricap + 1;
	}

	/**
	 * ARAM dükkânı: kilitli değilse ve dükkân alanındaysa açık; alandan çıkınca ya da şampiyon savaşındayken
	 * ({@code ekonomi.sampiyonSavasiSure}) kilitlenir. Alan: üsten en uzak dost nexus kulesinin mesafesi + {@code aram.dukkan.mcAlanPayi}
	 * (wiki: "slightly beyond the Nexus turrets"; nexus kulesi yoksa fıskiye yarıçapı).
	 */
	private static boolean aramDukkani(ServerPlayer p, Istatistik s) {
		if (ARAM_KILIDI.contains(p.getUUID())) return false;
		VadiNoktalari n = VadiNoktalari.get(p.level().getServer());
		if (!n.hazir()) return false;
		boolean savasta = Mac.oyunSuresi() - s.sonSampiyonSavasi < eko().get("sampiyonSavasiSure").getAsDouble() * 20;
		if (!savasta && dukkanAlaninda(p, n, s.takim)) return true;
		ARAM_KILIDI.add(p.getUUID());
		return false;
	}

	/** ARAM dükkân alanının yarıçapı (blok, üsten yatay): en uzak dost nexus kulesi + pay; kule yoksa fıskiye yarıçapı. */
	public static double aramDukkanYaricapi(VadiNoktalari n, String takim) {
		VadiNoktalari.Us us = n.us(takim);
		double en = -1;
		for (VadiNoktalari.YapiNoktasi y : n.yapilar()) {
			if (!y.takim.equals(takim) || !"nexusKule".equals(y.tur)) continue;
			en = Math.max(en, Math.hypot(y.x - us.x, y.z - us.z));
		}
		JsonObject d = LolVeri.aram().has("dukkan") ? LolVeri.aram().getAsJsonObject("dukkan") : new JsonObject();
		return en < 0 ? Ayarlar.get().macFiskiyeYaricap + 1 : en + (d.has("mcAlanPayi") ? d.get("mcAlanPayi").getAsDouble() : 0);
	}

	private static boolean dukkanAlaninda(ServerPlayer p, VadiNoktalari n, String takim) {
		VadiNoktalari.Us us = n.us(takim);
		return Math.hypot(p.getX() - us.x, p.getZ() - us.z) <= aramDukkanYaricapi(n, takim);
	}

	/** Dükkân kapalıyken alım/satım hatası: ARAM'da "yalnız ölünce açılır", klasikte {@code klasik} anahtarı. */
	private static String kapaliHata(String klasik) {
		return com.kuzencraft.sampiyonlar.Ceviri.kod(MacModu.aram() ? "sampiyonlar.aram.dukkan_kapali" : klasik);
	}

	/** ARAM: bu oyuncunun dükkânı ölene dek kilitli mi? (testler, HUD) */
	public static boolean aramKilitli(ServerPlayer p) {
		return ARAM_KILIDI.contains(p.getUUID());
	}

	/** Tarif: hedef eşya için sahip olunan (iç içe) parçaların yuva indisleri. */
	static List<Integer> parcalar(String id, List<String> sahip) {
		List<Integer> kullanilan = new ArrayList<>();
		parcaBul(id, sahip, new HashSet<>(), kullanilan, true);
		return kullanilan;
	}

	private static void parcaBul(String id, List<String> sahip, Set<Integer> dolu, List<Integer> kullanilan, boolean kok) {
		JsonObject e = LolVeri.esya(id);
		if (e == null || !e.has("parcalar")) return;
		for (JsonElement p : e.getAsJsonArray("parcalar")) {
			String pid = p.getAsString();
			int bulunan = -1;
			for (int i = 0; i < sahip.size(); i++) {
				if ((pid.equals(sahip.get(i)) || pid.equals(yerine(sahip.get(i)))) && !dolu.contains(i)) {
					bulunan = i;
					break;
				}
			}
			if (bulunan >= 0) {
				dolu.add(bulunan);
				kullanilan.add(bulunan);
			} else {
				parcaBul(pid, sahip, dolu, kullanilan, false);
			}
		}
	}

	/** Tariflerde yerine geçtiği eşya (json "yerine"; Azıcık Büyülü Çizme = Çizme) ya da null. */
	static String yerine(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		return e != null && e.has("yerine") ? e.get("yerine").getAsString() : null;
	}

	/** Dükkânda satılmayan eşya mı? (tur "run": rünlerin verdiği eşyalar; json "alinmaz") */
	public static boolean dukkandaYok(JsonObject e) {
		return e.has("alinmaz") && e.get("alinmaz").getAsBoolean() || e.has("tur") && "run".equals(e.get("tur").getAsString());
	}

	/** Bu eşyanın bu oyuncuya fiyatı (sahip olunan parçalar düşülmüş). */
	public static int fiyat(String id, List<String> sahip) {
		JsonObject e = LolVeri.esya(id);
		if (e == null) return Integer.MAX_VALUE;
		int f = e.get("altin").getAsInt();
		for (int i : parcalar(id, sahip)) f -= LolVeri.esya(sahip.get(i)).get("altin").getAsInt();
		return Math.max(0, f);
	}

	/** Oyuncuya özel fiyat (Destek rol görevi Kontrol Totemi indirimi dahil). */
	public static int fiyat(ServerPlayer p, String id, List<String> sahip) {
		int f = fiyat(id, sahip);
		if (Totemler.KONTROL.equals(id) && p != null) return RolGorevi.kontrolTotemiFiyati(p, f);
		return f;
	}

	static boolean cizmeMi(String id) {
		JsonObject e = id == null || id.isEmpty() ? null : LolVeri.esya(id);
		return e != null && e.has("tur") && "cizme".equals(e.get("tur").getAsString());
	}

	/** @return hata mesajı ya da null */
	public static String satinAl(ServerPlayer p, String id) {
		if (com.kuzencraft.sampiyonlar.champion.KitOdunc.esyaKilitli(p)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.odunc"); // ödünç kit: dükkân kapalı (LoL)
		Islem once = anlik(p);
		String hata = satinAlIc(p, id);
		if (hata == null && once != null && !Totemler.tusEsyasi(id)) kaydet(p, once);
		if (hata == null) com.kuzencraft.sampiyonlar.stat.Karisimlar.alindi(p, id); // 5 sn karışım alım kilidi
		if (hata == null && id.equals(HEDEF.get(p.getUUID()))) {
			HEDEF.remove(p.getUUID()); // hedef tamamlandı: kalkar, yenisi seçilebilir
			gonder(p);
		}
		return hata;
	}

	// --- Hedef eşya ---------------------------------------------------------------------------------------

	/** Oyuncunun hedef eşyası ("" yok). */
	public static String hedef(ServerPlayer p) {
		return HEDEF.getOrDefault(p.getUUID(), "");
	}

	/** Hedef eşyayı seç; aynı eşya ya da "" hedefi kaldırır. @return hata ya da null */
	public static String hedefSec(ServerPlayer p, String id) {
		if (Mac.istatistik(p) == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.bilinmeyen");
		if (id == null || id.isEmpty() || id.equals(HEDEF.get(p.getUUID()))) {
			HEDEF.remove(p.getUUID());
		} else {
			if (!DukkanKurali.hedefOlabilir(id)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.hedef_olamaz");
			HEDEF.put(p.getUUID(), id);
		}
		gonder(p);
		return null;
	}

	/** Hedefin sıradaki parçası (parası yeten; {@link DukkanKurali#siradakiParca}) ya da null. */
	public static String hedefParcasi(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		String h = HEDEF.get(p.getUUID());
		if (s == null || h == null) return null;
		List<String> sahip = new ArrayList<>(s.esyalar.subList(0, yuvaSayisi(s)));
		List<Integer> adet = new ArrayList<>();
		for (int i = 0; i < yuvaSayisi(s); i++) adet.add(s.adetler[i]);
		boolean carpmali = java.util.Arrays.asList(com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secili(p)).contains("carpma");
		boolean tuketildi = OrmanYavrusu.tuketildi(p);
		PlayerState ps = AbilityManager.durum(p);
		int seviye = ps == null || ps.statlar == null ? 1 : ps.statlar.seviye;
		String rolTamam = RolGorevi.tamamlandi(p) ? Roller.rol(p) : "";
		return DukkanKurali.siradakiParca(h, sahip, s.altin,
				id -> DukkanKurali.engel(id, sahip, adet, s.esyalar.get(Totemler.YUVA), carpmali, tuketildi, seviye, rolTamam) == null);
	}

	/** Hedefin sıradaki parçasını al (tek tuş; otomatik alma yok). @return hata ya da null */
	public static String hedefParcasiAl(ServerPlayer p) {
		if (!HEDEF.containsKey(p.getUUID())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.hedef_yok");
		if (!dukkanda(p)) return kapaliHata("sampiyonlar.dukkan.sadece_fiskiye_al");
		String parca = hedefParcasi(p);
		if (parca == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.hedef_yetmiyor");
		return satinAl(p, parca);
	}

	private static String satinAlIc(ServerPlayer p, String id) {
		JsonObject e = LolVeri.esya(id);
		Istatistik s = Mac.istatistik(p);
		if (e == null || s == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.bilinmeyen");
		if (!dukkanda(p)) return kapaliHata("sampiyonlar.dukkan.sadece_fiskiye_al");
		if (e.has("tur") && "donusum".equals(e.get("tur").getAsString())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.donusum");
		if (Totemler.tusEsyasi(id)) return Totemler.degistir(p, id);
		int yuva = yuvaSayisi(s); // görev yuvası açıksa o da sayılır (çizme tarifin parçası, tek çizme sınırı)
		List<String> sahip = new ArrayList<>(s.esyalar.subList(0, yuva));
		boolean destekSon = e.has("destekSon") && e.get("destekSon").getAsBoolean() && sahip.contains("dunyanin_odulu");
		boolean rolAcik = e.has("rolGorevi") && RolGorevi.tamamlandi(p) && e.get("rolGorevi").getAsString().equals(Roller.rol(p));
		if (e.has("tur") && "totem".equals(e.get("tur").getAsString()) || dukkandaYok(e) && !destekSon && !rolAcik) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.alinmaz");
		// Orman yavrusu kuralları (LoL 25.09+): Çarpma gerekir, tek; Çarpma alan önce yavru alır (tüketimler hariç); destek eşyasıyla dışlayıcı
		String tur = e.has("tur") ? e.get("tur").getAsString() : "";
		boolean carpmali = java.util.Arrays.asList(com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri.secili(p)).contains("carpma");
		boolean yavruVar = OrmanYavrusu.yavru(p) != null;
		boolean destekVar = false;
		for (String sh : sahip) if (DestekGorevi.destekEsyasiMi(sh)) destekVar = true;
		if ("orman".equals(tur)) {
			if (!carpmali) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.yavru_carpma");
			if (yavruVar) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.tek_yavru");
			if (destekVar) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.sinir_grubu", com.kuzencraft.sampiyonlar.Ceviri.ref("sampiyonlar.esya.dunya_atlasi"));
		} else if (DestekGorevi.destekEsyasiMi(id) && yavruVar) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.sinir_grubu", com.kuzencraft.sampiyonlar.Ceviri.ref("sampiyonlar.esya.ruzgar_yavrusu"));
		} else if (carpmali && !yavruVar && !"tuketim".equals(tur)) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.once_yavru");
		}
		// Karışımlar (LoL Elixir): 9. seviyeden itibaren; satın alınca 5 sn başka karışım yok
		PlayerState ps = AbilityManager.durum(p);
		int seviye = ps == null || ps.statlar == null ? 1 : ps.statlar.seviye;
		if (e.has("seviye") && seviye < e.get("seviye").getAsInt()) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.seviye_gerek", e.get("seviye").getAsInt());
		String kilit = com.kuzencraft.sampiyonlar.stat.Karisimlar.alimEngeli(p, id);
		if (kilit != null) return kilit;
		int fiyat = fiyat(p, id, sahip);
		if (s.altin < fiyat) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.yetersiz_altin_mesaj", s.altin, fiyat);
		int yigin = e.has("yigin") ? e.get("yigin").getAsInt() : 1;
		// Kontrol totemi: en fazla 2 taşınır (LoL), ayrı yığın açılmasın
		if (Totemler.KONTROL.equals(id)) {
			int adet = 0;
			for (int i = 0; i < yuva; i++) if (id.equals(s.esyalar.get(i))) adet += s.adetler[i];
			if (adet >= yigin) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.kontrol_siniri", yigin);
		}
		// Üst üste binen (iksir): var olan yığına ekle
		if (yigin > 1) {
			for (int i = 0; i < yuva; i++) {
				if (id.equals(s.esyalar.get(i)) && s.adetler[i] < yigin) {
					s.altin -= fiyat;
					s.adetler[i]++;
					return alindi(p, e, s);
				}
			}
		}
		List<Integer> tuketilen = parcalar(id, sahip);
		String sinir = DukkanKurali.sinirEngeli(id, sahip, tuketilen); // LoL eşya sınırı (aynı gruptan tek eşya)
		if (sinir != null) return sinir;
		boolean cizme = cizmeMi(id);
		if (cizme) {
			String bekle = com.kuzencraft.sampiyonlar.stat.Runler.cizmeEngeli(p); // Büyülü Ayakkabı: bedava çizme gelene kadar çizme yok
			if (bekle != null) return bekle;
			for (int i = 0; i < yuva; i++) {
				if (cizmeMi(sahip.get(i)) && !tuketilen.contains(i)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.tek_cizme");
			}
		}
		int bos = -1;
		// Alt rol görevi: çizme hep görev yuvasına (tek çizme kuralı gereği orası boş ya da bu tarifte tüketiliyor); başka eşya oraya girmez
		if (cizme && s.gorevYuvasi) bos = gorevYuvasi();
		else for (int i = 0; i < yuvaSayisi() && bos < 0; i++) if (sahip.get(i).isEmpty() || tuketilen.contains(i)) bos = i;
		if (bos < 0) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.yuva_dolu");
		for (int i : tuketilen) {
			s.esyalar.set(i, "");
			s.adetler[i] = 0;
		}
		s.altin -= fiyat;
		s.esyalar.set(bos, id);
		s.adetler[bos] = e.has("dolanIksir") ? e.getAsJsonObject("dolanIksir").get("sarj").getAsInt() : 1; // Doldurulabilir İksir: dolu şarjla
		return alindi(p, e, s);
	}

	/** Eşya dönüşümü (Mana Akışı doldu): {@code eski}'nin ilk yuvası {@code yeni} olur. @return dönüştü mü */
	public static boolean donustur(ServerPlayer p, String eski, String yeni) {
		Istatistik s = Mac.istatistik(p);
		JsonObject e = LolVeri.esya(yeni);
		if (s == null || e == null) return false;
		for (int i = 0; i < yuvaSayisi(s); i++) {
			if (!eski.equals(s.esyalar.get(i))) continue;
			s.esyalar.set(i, yeni);
			s.adetler[i] = 1;
			gecmisiSil(p); // LoL: eşya dönüşünce geri alınamaz
			statlariUygula(p);
			p.sendSystemMessage(Component.translatable("sampiyonlar.dukkan.uyandi", com.kuzencraft.sampiyonlar.Ceviri.esyaAdi(yeni)).withStyle(ChatFormatting.LIGHT_PURPLE));
			Sesler.arayuz(p, ModSesleri.ESYA_DONUSTU, 0.8F, 1.0F);
			return true;
		}
		return false;
	}

	private static String alindi(ServerPlayer p, JsonObject e, Istatistik s) {
		com.kuzencraft.sampiyonlar.stat.Runler.satinAlindi(p, e); // Geri Ödeme
		statlariUygula(p);
		Sesler.arayuz(p, ModSesleri.DUKKAN_AL, 0.7F, 1.0F);
		gonder(p);
		return null;
	}

	/** Bir yuvadaki eşyayı (yığından bir tane) sat. @return hata ya da null */
	public static String sat(ServerPlayer p, int yuva) {
		if (com.kuzencraft.sampiyonlar.champion.KitOdunc.esyaKilitli(p)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.odunc"); // ödünç kit: dükkân kapalı (LoL)
		Islem once = anlik(p);
		Istatistik s = Mac.istatistik(p);
		String id = s != null && yuva >= 0 && yuva < yuvaSayisi(s) ? s.esyalar.get(yuva) : "";
		String hata = satIc(p, yuva);
		// Satışı kalıcı etki veren eşya (Bisküvi: +30 azami can) geri alınamaz: sat → geri al → sat ile can birikmesin
		if (hata == null && com.kuzencraft.sampiyonlar.stat.Runler.kaliciSatis(id)) gecmisiSil(p);
		else if (hata == null && once != null) kaydet(p, once);
		return hata;
	}

	// --- Geri al ------------------------------------------------------------------------------------------

	/** İşlemden önceki durum (altinFarki alanında şimdilik altının kendisi; kaydet farkı hesaplar). */
	private static Islem anlik(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		if (s == null) return null;
		int y = yuvaSayisi() + 1; // görev yuvası hep dahil (kapalıyken boş)
		return new Islem(s.altin, s.esyalar.subList(0, y).toArray(new String[0]), java.util.Arrays.copyOf(s.adetler, y));
	}

	private static void kaydet(ServerPlayer p, Islem once) {
		Istatistik s = Mac.istatistik(p);
		if (s == null) return;
		var yigin = GECMIS.computeIfAbsent(p.getUUID(), k -> new java.util.ArrayDeque<>());
		yigin.push(new Islem(s.altin - once.altinFarki(), once.esyalar(), once.adetler()));
		while (yigin.size() > GECMIS_SINIRI) yigin.removeLast();
		gonder(p);
	}

	/** Geri alınabilecek işlem var mı? */
	public static boolean geriAlinabilir(ServerPlayer p) {
		var yigin = GECMIS.get(p.getUUID());
		return yigin != null && !yigin.isEmpty();
	}

	/** Geri alma geçmişini sil (dükkândan çıkma, savaş, eşya etkini/tüketim, dönüşüm). */
	public static void gecmisiSil(ServerPlayer p) {
		if (GECMIS.remove(p.getUUID()) != null) gonder(p);
	}

	/** Son satın alma/satmayı geri al: yuvalar eski hâline döner, altın farkı geri verilir/alınır. @return hata ya da null */
	public static String geriAl(ServerPlayer p) {
		if (com.kuzencraft.sampiyonlar.champion.KitOdunc.esyaKilitli(p)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.odunc"); // ödünç kit: dükkân kapalı (LoL)
		Istatistik s = Mac.istatistik(p);
		var yigin = GECMIS.get(p.getUUID());
		if (s == null || yigin == null || yigin.isEmpty()) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.geri_al_yok");
		if (!dukkanda(p)) {
			gecmisiSil(p);
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.geri_al_yok");
		}
		Islem i = yigin.peek();
		if (s.altin - i.altinFarki() < 0) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.geri_al_yok");
		yigin.pop();
		s.altin -= i.altinFarki();
		for (int k = 0; k < i.esyalar().length; k++) {
			s.esyalar.set(k, i.esyalar()[k]);
			s.adetler[k] = i.adetler()[k];
		}
		statlariUygula(p);
		Sesler.arayuz(p, ModSesleri.DUKKAN_GERI_AL, 0.7F, 1.0F);
		gonder(p);
		return null;
	}

	/** Satış altını: fiyat × oran, aşağı yuvarlanır (350 × 0,7 = 244,999... kayan nokta hatası 244 değil 245 versin). */
	public static int satisAltini(int fiyat, double oran) {
		return (int) Math.floor(fiyat * oran + 1e-6);
	}

	private static String satIc(ServerPlayer p, int yuva) {
		Istatistik s = Mac.istatistik(p);
		if (s == null || yuva < 0 || yuva >= yuvaSayisi(s)) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.gecersiz_yuva");
		if (!dukkanda(p)) return kapaliHata("sampiyonlar.dukkan.sadece_fiskiye_sat");
		JsonObject e = LolVeri.esya(s.esyalar.get(yuva));
		if (e == null) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.yuva_bos");
		// Orman yavruları LoL V25.09'dan beri satılamaz (json "satis": 0): nedenini söyle
		if (e.has("satis") && e.get("satis").getAsDouble() <= 0) {
			return e.has("yavru") ? com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.yavru_satilamaz", OrmanYavrusu.sonEvrimOdulu())
					: com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.satilamaz");
		}
		double oran = e.has("satis") ? e.get("satis").getAsDouble() : eko().get("satisOrani").getAsDouble();
		s.altin += satisAltini(e.get("altin").getAsInt(), oran);
		com.kuzencraft.sampiyonlar.stat.Runler.esyaSatildi(p, s.esyalar.get(yuva)); // Bisküvi: satınca da kalıcı can
		if (e.has("dolanIksir")) s.adetler[yuva] = 0; // Doldurulabilir İksir: adet = şarj, eşya tek parça satılır
		if (--s.adetler[yuva] <= 0) {
			s.adetler[yuva] = 0;
			s.esyalar.set(yuva, "");
		}
		statlariUygula(p);
		Sesler.arayuz(p, ModSesleri.DUKKAN_SAT, 0.7F, 1.0F);
		gonder(p);
		return null;
	}

	/** Eşya tuşu (5-0): eşyanın etkin özelliğini kullan (şimdilik iksir). @return hata ya da null */
	public static String kullan(ServerPlayer p, int yuva) {
		Istatistik s = Mac.istatistik(p);
		// Ortak kitle kontrol kapısı: sersem / havada / bastırılmış iken eşya etkini, iksir ve totem kullanılamaz (LoL)
		if (s != null && !Mac.oluMu(p) && KitleKontrol.esyaKullanamaz(p)
				&& !com.kuzencraft.sampiyonlar.stat.EsyaPasifleriFiziksel.kitleKontroldeKullanilir(p, yuva >= 0 && yuva < s.esyalar.size() ? s.esyalar.get(yuva) : null)) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.kk_engeli");
		}
		// Ödünç kit (Viego'nun ele geçirmesi): eşyalar kaynağın, etkinleri ve sarf malzemesi kullanılamaz; totem sahibinin kalır
		if (yuva != Totemler.YUVA && com.kuzencraft.sampiyonlar.champion.KitOdunc.esyaKilitli(p)) {
			return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.odunc");
		}
		// " tuşu: totem yuvası (gizli totem; Gözcü Gözü alındıysa geçici olarak o)
		if (s != null && yuva == Totemler.YUVA) {
			String y = s.esyalar.get(Totemler.YUVA);
			return Gozcu.GOZ.equals(y) ? Gozcu.gozKullan(p) : KahinMercegi.ID.equals(y) ? KahinMercegi.kullan(p) : Totemler.UZAK.equals(y) ? Totemler.uzakKoy(p) : Totemler.gizliKoy(p);
		}
		if (s == null || yuva < 0 || yuva >= yuvaSayisi()) return null;
		String id = s.esyalar.get(yuva);
		if (id.isEmpty()) return null;
		gecmisiSil(p); // LoL: eşya etkini ya da tüketim kullanılınca geri alma geçmişi silinir
		// Karışım (LoL Elixir): ölüyken de içilir; aynı anda tek karışım
		if (com.kuzencraft.sampiyonlar.stat.Karisimlar.karisimMi(id)) {
			com.kuzencraft.sampiyonlar.stat.Karisimlar.ic(p, id);
			if (--s.adetler[yuva] <= 0) {
				s.adetler[yuva] = 0;
				s.esyalar.set(yuva, "");
			}
			GeriCagir.iptal(p, "eşya");
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.7F, 0.9F);
			gonder(p);
			return null;
		}
		// Ölüyken yalnızca "oluyken" işaretli etkinler (Kurtuluş Feneri; wiki Redemption: "Can be used while dead")
		if (Mac.oluMu(p) && !oluykenKullanilir(id)) return null;
		if (Totemler.KONTROL.equals(id)) {
			String h = Totemler.kontrolKoy(p);
			if (h != null) return h.isEmpty() ? null : h;
			if (--s.adetler[yuva] <= 0) {
				s.adetler[yuva] = 0;
				s.esyalar.set(yuva, "");
			}
			gonder(p);
			return null;
		}
		if (LolVeri.esya(id) != null && "run".equals(LolVeri.esya(id).get("tur").getAsString())) {
			// Rünlerin verdiği tüketimler (Bisküvi, Üç İksir'in iksirleri)
			String h = com.kuzencraft.sampiyonlar.stat.Runler.esyaKullan(p, id);
			if (h != null) return h;
			if (--s.adetler[yuva] <= 0) {
				s.adetler[yuva] = 0;
				s.esyalar.set(yuva, "");
			}
			GeriCagir.iptal(p, "eşya");
			p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.7F, 1.2F);
			statlariUygula(p);
			gonder(p);
			return null;
		}
		if (LolVeri.esya(id) != null && LolVeri.esya(id).has("dolanIksir")) return dolanIksirIc(p, s, yuva, LolVeri.esya(id).getAsJsonObject("dolanIksir"));
		if (DestekGorevi.totemliDestekEsyasi(id)) {
			String h = DestekGorevi.totemKullan(p, s, yuva);
			if (h == null) GeriCagir.iptal(p, "totem");
			return h;
		}
		if (!"can_iksiri".equals(id)) {
			// Etkin eşyalar (Kum Saati, Kehanet Kalkanı, Demir Madalyon, Kurtuluş Feneri)
			String h = com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.kullan(p, id);
			if (h == null) {
				GeriCagir.iptal(p, "eşya");
				gonder(p); // bekleme HUD'da hemen görünsün
			}
			return h != null && h.isEmpty() ? null : h;
		}
		for (Iksir i : IKSIRLER) if (i.oyuncu().equals(p.getUUID())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.iksir_etkisinde");
		// Zaman Büken Tonik (rün): iyileşmenin bir kısmı hemen, kalanı aynı hızla daha kısa sürede
		double anlik = com.kuzencraft.sampiyonlar.stat.Runler.iksirAnlik(p);
		if (anlik > 0) p.heal((float) (eko().get("iksirCan").getAsDouble() * anlik));
		IKSIRLER.add(new Iksir(p.getUUID(), (int) Math.round(eko().get("iksirSure").getAsDouble() * 20 * (1 - anlik)),
				eko().get("iksirCan").getAsDouble() / (eko().get("iksirSure").getAsDouble() * 20)));
		if (--s.adetler[yuva] <= 0) {
			s.adetler[yuva] = 0;
			s.esyalar.set(yuva, "");
		}
		GeriCagir.iptal(p, "eşya");
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.7F, 1.0F);
		gonder(p);
		return null;
	}

	/**
	 * Doldurulabilir İksir: adet = şarj; şarj bitince eşya yuvada kalır, fıskiyede ({@link #iksirleriDoldur}) dolar. Can
	 * İksiri ile aynı iksir kuralı (aynı anda bir iksir etkisi).
	 */
	private static String dolanIksirIc(ServerPlayer p, Istatistik s, int yuva, JsonObject v) {
		if (s.adetler[yuva] <= 0) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.sarj_yok");
		for (Iksir i : IKSIRLER) if (i.oyuncu().equals(p.getUUID())) return com.kuzencraft.sampiyonlar.Ceviri.kod("sampiyonlar.dukkan.iksir_etkisinde");
		double can = v.get("can").getAsDouble(), sure = v.get("sure").getAsDouble() * 20;
		double anlik = com.kuzencraft.sampiyonlar.stat.Runler.iksirAnlik(p); // Zaman Büken Tonik
		if (anlik > 0) p.heal((float) (can * anlik));
		IKSIRLER.add(new Iksir(p.getUUID(), (int) Math.round(sure * (1 - anlik)), can / sure));
		s.adetler[yuva]--;
		GeriCagir.iptal(p, "eşya");
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.7F, 1.1F);
		gonder(p);
		return null;
	}

	/** Fıskiyedeki oyuncunun Doldurulabilir İksir şarjları dolar (LoL: dükkânı ziyaret edince). */
	private static void iksirleriDoldur(ServerPlayer p) {
		Istatistik s = Mac.istatistik(p);
		if (s == null) return;
		for (int i = 0; i < yuvaSayisi(); i++) {
			JsonObject e = LolVeri.esya(s.esyalar.get(i));
			if (e == null || !e.has("dolanIksir")) continue;
			int sarj = e.getAsJsonObject("dolanIksir").get("sarj").getAsInt();
			if (s.adetler[i] < sarj) s.adetler[i] = sarj;
		}
	}

	/**
	 * Eşyayı bedava ver (rünler: Büyülü Ayakkabı, Bisküvi, Üç İksir): yığına ya da boş yuvaya. Geri alma geçmişi silinir (eski
	 * durum geri gelirse eşya kaybolurdu). @return verildi mi (envanter doluysa hayır; rün yer açılınca yeniden dener)
	 */
	public static boolean bedavaVer(ServerPlayer p, String id) {
		Istatistik s = Mac.istatistik(p);
		JsonObject e = LolVeri.esya(id);
		if (s == null || e == null) return false;
		int yuva = yuvaSayisi(), yigin = e.has("yigin") ? e.get("yigin").getAsInt() : 1, bos = -1;
		boolean gorevCizmesi = s.gorevYuvasi && cizmeMi(id); // Alt rol görevi: bedava çizme de görev yuvasına
		if (gorevCizmesi && s.esyalar.get(gorevYuvasi()).isEmpty()) bos = gorevYuvasi();
		for (int i = 0; i < yuva && !gorevCizmesi; i++) {
			if (yigin > 1 && id.equals(s.esyalar.get(i)) && s.adetler[i] < yigin) {
				bos = i;
				break;
			}
			if (bos < 0 && s.esyalar.get(i).isEmpty()) bos = i;
		}
		if (bos < 0) return false;
		if (s.esyalar.get(bos).isEmpty()) {
			s.esyalar.set(bos, id);
			s.adetler[bos] = 1;
		} else {
			s.adetler[bos]++;
		}
		gecmisiSil(p);
		statlariUygula(p);
		p.sendSystemMessage(Component.translatable("sampiyonlar.dukkan.run_esyasi", com.kuzencraft.sampiyonlar.Ceviri.esyaAdi(id)).withStyle(ChatFormatting.AQUA));
		Sesler.arayuz(p, ModSesleri.DUKKAN_AL, 0.7F, 1.1F);
		gonder(p);
		return true;
	}

	/** Etkin özelliği ölüyken de kullanılabilir mi? (json aktif.oluyken) */
	public static boolean oluykenKullanilir(String id) {
		JsonObject e = LolVeri.esya(id);
		if (e == null || !e.has("aktif")) return false;
		JsonObject a = e.getAsJsonObject("aktif");
		return a.has("oluyken") && a.get("oluyken").getAsBoolean();
	}

	/** Eşyaların toplam istatistiklerini şampiyona yaz. */
	public static void statlariUygula(ServerPlayer p) {
		PlayerState ps = AbilityManager.durum(p);
		Istatistik s = Mac.istatistik(p);
		if (ps == null || ps.statlar == null || s == null) return;
		Map<String, Double> toplam = new HashMap<>();
		for (int i = 0; i < yuvaSayisi(s); i++) {
			JsonObject e = LolVeri.esya(s.esyalar.get(i));
			if (e == null) continue;
			for (Map.Entry<String, JsonElement> st : e.getAsJsonObject("statlar").entrySet()) {
				// Sebat çarpımsal birleşir (LoL): 1 − (1−a)(1−b)
				toplam.merge(st.getKey(), st.getValue().getAsDouble(),
						"sebat".equals(st.getKey()) ? (a, b) -> 1 - (1 - a) * (1 - b) : Double::sum);
			}
		}
		for (String k : STATLAR) ps.statlar.kaliciAyarla(k, "esya", toplam.getOrDefault(k, 0.0));
		DestekGorevi.esyaDegisti(p);
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.guncelle(p, s.esyalar.subList(0, yuvaSayisi(s)));
		ps.statlar.mana = Math.min(ps.statlar.mana, ps.statlar.maxMana());
		StatMotoru.uygula(p, ps.statlar);
	}

	// --- Altın ----------------------------------------------------------------------------------------------

	public static void altinVer(ServerPlayer p, int miktar) {
		altinVer(p, miktar, null);
	}

	/**
	 * @param konum altının geldiği birimin başı (minyon, canavar): verilirse "+N" orada yükselir (LoL); yoksa yetenek
	 *              barının üstündeki yazı (küresel/pasif altın gibi bir birime bağlı olmayan kazançlar)
	 */
	public static void altinVer(ServerPlayer p, int miktar, net.minecraft.world.phys.Vec3 konum) {
		Istatistik ist = Mac.istatistik(p);
		if (ist == null || miktar <= 0) return;
		ist.altin += miktar;
		if (konum != null && com.kuzencraft.sampiyonlar.champion.GorselEfekt.altinYazisi(p, konum, miktar)) return;
		p.sendOverlayMessage(Component.translatable("sampiyonlar.dukkan.altin_kazandin", miktar).withStyle(ChatFormatting.GOLD));
	}

	/** Ölen birimin başı (altın yazısının çıktığı yer). */
	public static net.minecraft.world.phys.Vec3 bas(net.minecraft.world.entity.Entity e) {
		return e.position().add(0, e.getBbHeight() + 0.5, 0);
	}

	/** Şampiyon öldürme altını (kurbanın seviyesine göre) + ilk kan; asistçilere ödülün yarısı (tabanın yarısıyla sınırlı) bölünür. */
	public static int oldurmeAltini(int kurbanSeviye) {
		JsonObject o = eko().getAsJsonObject("oldurmeAltini");
		double a = o.get("taban").getAsDouble() + o.get("seviyeBasi").getAsDouble() * Math.max(0, kurbanSeviye - o.get("artisBaslangicSeviye").getAsInt());
		return (int) Math.min(o.get("enFazla").getAsDouble(), a);
	}

	static void oldurme(ServerPlayer kurban, ServerPlayer olduren, List<ServerPlayer> asistciler) {
		Istatistik ks = Mac.istatistik(kurban);
		PlayerState kps = AbilityManager.durum(kurban);
		int sv = kps == null || kps.statlar == null ? 1 : kps.statlar.seviye;
		if (olduren == null) return; // şampiyon olmayan öldürünce ödül dağıtılmaz
		int taban = oldurmeAltini(sv);
		int odul = ks == null ? taban : Odul.oldurmeOdulu(ks, sv);
		double kapatmaPayi = Math.max(0, odul - taban);
		if (kapatmaPayi > 0) {
			// Takım üstünlüğüne göre bastırma (6:00 sonrası; kurbanın takımı açıkça önde değilse)
			MinecraftServer server = kurban.level().getServer();
			double b = Odul.bastirma(Mac.oyunSuresi(), takimDegeri(server, Takimlar.takimi(kurban)), takimDegeri(server, Takimlar.takimi(olduren)));
			if (b > 0) {
				int yeni = (int) Math.round(kapatmaPayi * (1 - b));
				odul -= (int) Math.round(kapatmaPayi) - yeni;
				kapatmaPayi = yeni;
			}
		}
		boolean ilkMi = !ilkKan;
		double aramCarpani = Odul.aramCarpani(Mac.oyunSuresi(), ilkMi); // ARAM: erken oyun azaltması × ilk kan; klasikte 1
		if (aramCarpani != 1) {
			odul = (int) Math.round(odul * aramCarpani);
			kapatmaPayi *= aramCarpani;
		}
		if (kapatmaPayi >= 50) {
			int kp = (int) kapatmaPayi;
			Takimlar.duyurGoreli(kurban.level().getServer(), Takimlar.takimi(olduren), dost -> Component.translatable("sampiyonlar.dukkan.kapatma", olduren.getScoreboardName(), kurban.getScoreboardName(), kp)
					.withStyle(dost ? ChatFormatting.GOLD : ChatFormatting.RED));
		}
		int ilk = 0;
		if (!ilkKan) {
			ilkKan = true;
			ilk = eko().get("ilkKan").getAsInt();
			for (ServerPlayer p : kurban.level().getServer().getPlayerList().getPlayers()) {
				p.sendSystemMessage(Component.translatable("sampiyonlar.dukkan.ilk_kan", olduren.getScoreboardName(), odul + ilk)
						.withStyle(Takimlar.MAVI.equals(Takimlar.takimi(olduren)) ? ChatFormatting.BLUE : ChatFormatting.RED));
			}
		}
		// Alt rol görevinin ek altını verilir ama ödül birikimine (Odul.oldurmeKazanci) ve kurbanın düşüşüne (dagitilan) girmez
		altinVer(olduren, odul + ilk + RolGorevi.katilimEkAltin(olduren), bas(kurban));
		Istatistik os = Mac.istatistik(olduren);
		if (os != null) Odul.oldurmeKazanci(os, odul + ilk, kapatmaPayi);
		double dagitilan = odul + ilk;
		if (!asistciler.isEmpty()) {
			// Asist: ödülün yarısı (en fazla tabanın yarısı) asistçilere eşit bölünür
			double oran = eko().get("asistOrani").getAsDouble();
			// Erken oyunda asist altını azalır (%50 → %100, oyun süresine göre)
			double havuz = Odul.asistHavuzu(odul, taban, oran, Mac.oyunSuresi(), ilkMi); // ARAM: sabit havuz (aram.json)
			int pay = (int) Math.round(havuz / asistciler.size());
			double payKapatma = odul > 0 ? pay * kapatmaPayi / odul : 0;
			for (ServerPlayer a : asistciler) {
				altinVer(a, pay + RolGorevi.katilimEkAltin(a));
				Istatistik as = Mac.istatistik(a);
				if (as != null) Odul.oldurmeKazanci(as, pay, payKapatma);
				dagitilan += pay;
			}
		}
		if (ks != null) Odul.olum(ks, sv, dagitilan);
	}

	/** Oyuncunun değeri: elindeki altın + eşyalarının fiyatı (LoL'deki takım altını karşılaştırması için). */
	public static int deger(Istatistik s) {
		int t = s.altin;
		for (int i = 0; i < s.esyalar.size(); i++) {
			JsonObject e = s.esyalar.get(i).isEmpty() ? null : LolVeri.esya(s.esyalar.get(i));
			if (e != null && e.has("altin")) t += e.get("altin").getAsInt() * (e.has("dolanIksir") ? 1 : Math.max(1, s.adetler[i]));
		}
		return t;
	}

	/** Bir takımın (çevrimiçi oyuncularının) toplam değeri. */
	public static double takimDegeri(MinecraftServer server, String takim) {
		double t = 0;
		if (takim == null) return 0;
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			Istatistik s = Mac.istatistik(p);
			if (s != null && takim.equals(s.takim)) t += deger(s);
		}
		return t;
	}

	/** Minyon/canavar altını (LoL "GV"): altın verir ve ödül birikimine yazar. */
	public static void gvAltinVer(ServerPlayer p, int miktar, net.minecraft.world.entity.Entity olen) {
		gvAltinVer(p, miktar, 0, olen);
	}

	/**
	 * {@link #gvAltinVer(ServerPlayer, int, net.minecraft.world.entity.Entity)} + ödül birikimine girmeyen ek altın.
	 * @param ek altın üreten etkiden gelen pay (Alt rol görevinin minyon başına ek altını): verilir, birikime yazılmaz (wiki
	 *           Champion gold bounties: "Gold-generating champion, item and rune effects never count toward champion bounties")
	 */
	public static void gvAltinVer(ServerPlayer p, int miktar, int ek, net.minecraft.world.entity.Entity olen) {
		altinVer(p, miktar + Math.max(0, ek), olen == null ? null : bas(olen));
		Istatistik s = Mac.istatistik(p);
		if (s != null) Odul.gvKazanci(s, miktar);
	}

	/**
	 * Destek görev eşyasının ürettiği altın: ödül birikimine GV olarak girer (wiki Champion gold bounties, GV kaynakları:
	 * minyon ve canavar altını "as well as Support item generation").
	 * @param konum dürtmede hedefin başı ("+N" orada yükselir); null = sessiz (pasif akış: her yarım saniyede yazı çıkmasın,
	 *              genel pasif altın gibi)
	 */
	public static void destekAltiniVer(ServerPlayer p, int miktar, net.minecraft.world.phys.Vec3 konum) {
		Istatistik s = Mac.istatistik(p);
		if (s == null || miktar <= 0) return;
		if (konum != null) altinVer(p, miktar, konum);
		else s.altin += miktar;
		Odul.gvKazanci(s, miktar);
	}

	// --- İstemciye --------------------------------------------------------------------------------------------

	public static void gonder(ServerPlayer p) {
		if (!ServerPlayNetworking.canSend(p, EnvanterPayload.TYPE)) return;
		Istatistik s = Mac.istatistik(p);
		if (s == null) {
			if (ENVANTER_GIDEN.gerekli(p, EnvanterPayload.BOS, p.level().getServer().getTickCount())) ServerPlayNetworking.send(p, EnvanterPayload.BOS);
			return;
		}
		// Görev yuvası açıksa liste bir uzar (son eleman = görev yuvası): istemci açık olduğunu listenin boyundan anlar
		List<String> e = new ArrayList<>(s.esyalar.subList(0, yuvaSayisi(s)));
		List<Integer> a = new ArrayList<>();
		for (int i = 0; i < yuvaSayisi(s); i++) a.add(s.adetler[i]);
		List<Integer> kalan = new ArrayList<>(), toplam = new ArrayList<>();
		for (String id : e) {
			kalan.add(id.isEmpty() ? 0 : com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.aktifBekleme(p, id));
			toplam.add(id.isEmpty() ? 0 : com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.aktifToplamBekleme(p, id));
		}
		EnvanterPayload paket = new EnvanterPayload(true, s.altin, e, a, dukkanda(p), s.esyalar.get(Totemler.YUVA),
				s.adetler[Totemler.YUVA], Gozcu.GOZ.equals(s.esyalar.get(Totemler.YUVA)) ? Gozcu.kalanSn(p) : Totemler.dolumSn(p), kalan, toplam,
				geriAlinabilir(p), OrmanYavrusu.yavru(p) == null ? EnvanterPayload.Yavru.YOK
						: new EnvanterPayload.Yavru(OrmanYavrusu.odul(p), OrmanYavrusu.tuketildi(p)), hedef(p),
				RolGorevi.tamamlandi(p) ? Roller.rol(p) : "");
		// Değişmediyse gönderme (Ar-Ge 8 P4): yarım saniyede bir herkese aynı envanter gidiyordu
		if (ENVANTER_GIDEN.gerekli(p, paket, p.level().getServer().getTickCount())) ServerPlayNetworking.send(p, paket);
	}

	/** Oyuncuya son giden envanter paketi. */
	private static final com.kuzencraft.sampiyonlar.network.DegisinceGonder ENVANTER_GIDEN = new com.kuzencraft.sampiyonlar.network.DegisinceGonder();

	/**
	 * Tab tablosu / maç sonu için eşya yuvalarının kopyası. Eşya kimliği olduğu gibi gider: ikonu istemcide
	 * client/EsyaIkonu çizer (özgün doku, yoksa json "ikon" Minecraft eşyası).
	 */
	public static List<String> ikonlar(List<String> esyalar) {
		return new ArrayList<>(esyalar);
	}

	static { MacDurumu.kaydet("Dukkan", MacDurumu.DUNYA, null, b -> sifirla(), b -> sifirla()); MacDurumu.kanca("Dukkan.pasifAltinKapali", () -> pasifAltinKapali = false); } // sıfırlama defteri: + Totemler, EsyaPasifleri
}
