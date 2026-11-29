package com.kuzencraft.sampiyonlar.champion;

import com.kuzencraft.sampiyonlar.Ayarlar;
import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.network.DurumPayload;
import com.kuzencraft.sampiyonlar.network.EfektPayload;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.Vec3;

/** Sunucu tarafı: bekleme süreleri, yetenek kullanımı, isabet olayları ve HUD senkronu. */
public final class AbilityManager {
	private static final Map<UUID, PlayerState> DURUMLAR = new HashMap<>();
	private static final Map<UUID, DurumPayload> SON_GONDERILEN = new HashMap<>();

	private AbilityManager() {}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer oyuncu : server.getPlayerList().getPlayers()) {
				HataKalkani.oyuncu(oyuncu, "şampiyon tick", () -> tick(oyuncu)); // bir oyuncunun hatası maçı düşürmesin
			}
		});

		ServerLivingEntityEvents.AFTER_DAMAGE.register(AbilityManager::hasarSonrasi);
		// Öldüren hasar AFTER_DAMAGE'i tetiklemez; ölümler ayrı bildirilir
		ServerLivingEntityEvents.AFTER_DEATH.register(AbilityManager::olumBildir);
		KitleKontrol.init();
		Mermi.init();
		Hareket.init();
		Destek.init();
		Alan.init();
		Golgeler.init();
		OlumIsareti.init();
		Kanama.init();
		GeciciOznitelik.init();
		Kanal.init();
		BuyuKalkani.init();
		com.kuzencraft.sampiyonlar.stat.Runler.init();
		GeciciDuvar.init();
		YonluKalkan.init();
		OlumErtele.init(); // Parti 14
		Alay.init();
		OlumErteleme.init(); // Mac.init'ten önce: ertelenen ölüm maça hiç düşmesin
		HedefliAtis.init(); // Parti 15
		Kamuflaj.init(); // Parti 16
		Yutma.init(); // Parti 16
		ServerTickEvents.END_SERVER_TICK.register(com.kuzencraft.sampiyonlar.stat.EsyaPasifleri::tick);
		Zamanlayici.init(); // EsyaPasifleri'nin ardından: eşya pasiflerinin gecikmeli işleri eskisi gibi en sonda

		OyuncuCikisi.dinle("yetenek durumu", oyuncu -> {
			// Maçtaki oyuncunun durumu (seviye, TP, dereceler, mana, eşya bonusları, beklemeler) UUID ile saklanır:
			// düşüp geri gelen kaldığı yerden devam eder (mac/YenidenBaglanma). Maç bitince Mac temizler.
			if (!com.kuzencraft.sampiyonlar.mac.Mac.mactaMi(oyuncu)) DURUMLAR.remove(oyuncu.getUUID());
			SON_GONDERILEN.remove(oyuncu.getUUID()); // geri gelince HUD durumu yeniden gönderilsin
			// Bekleyen işler eski oyuncu nesnesini tutar: geri gelince (yeni nesne, aynı UUID) toplu çalışmasın
			Zamanlayici.temizle(oyuncu);
		});
	}

	/**
	 * Bir canlı öldü: katılım (öldürme/asist) pasifleri, her şampiyonun {@link Champion#oldu} kancası ve ölen şampiyon
	 * oyuncuysa {@link #oyuncuOldu}. İki yerden çağrılır: gerçek ölüm ({@code AFTER_DEATH}) ve maç ölümü
	 * ({@code Mac.olumIzni}: oyuncu ölmez, izleyici olur; o yüzden {@code AFTER_DEATH} hiç gelmez). Bir kancanın hatası
	 * ötekileri ve ölüm akışını durdurmaz.
	 */
	public static void olumBildir(LivingEntity olen, DamageSource kaynak) {
		HataKalkani.calistir("katılım ölüm", () -> Katilim.oldu(olen, kaynak));
		for (Champion c : ChampionRegistry.all()) {
			HataKalkani.calistir(c.id() + ".oldu", () -> c.oldu(olen, kaynak));
		}
		if (olen instanceof ServerPlayer p) oyuncuOldu(p);
	}

	/**
	 * Şampiyon oyuncu öldü (maçta izleyici olmak üzere): süren kanalı keser, atılmayı durdurur, bekleyen gecikmeli işleri
	 * siler ve şampiyona süren yetenek durumunu bitirtir ({@link Champion#olunce}); dirilince hiçbiri kaldığı yerden
	 * sürmez. Seviye, eşya, mana, beklemeler ve kalıcı yükler kalır. {@link #olumBildir} çağırır.
	 */
	public static void oyuncuOldu(ServerPlayer oyuncu) {
		HataKalkani.calistir("ölüm: kanal", () -> Kanal.kes(oyuncu));
		Hareket.durdur(oyuncu, Hareket.Kesilme.OLUM);
		Zamanlayici.temizle(oyuncu);
		HataKalkani.calistir("ölüm: eşya", () -> com.kuzencraft.sampiyonlar.stat.EsyaPasifleriTank.oldu(oyuncu)); // Şan yükü gider
		PlayerState s = DURUMLAR.get(oyuncu.getUUID());
		if (s != null) HataKalkani.oyuncu(oyuncu, s.sampiyon.id() + ".olunce", () -> s.sampiyon.olunce(oyuncu, s));
	}

	/**
	 * Şampiyonu değişen / bırakan oyuncunun süreli rün ve eşya kayıtları (yanma, bölge, bekleyen etki): sahibi artık o
	 * şampiyon değil, kayıtların hasarı yeni (ya da olmayan) statlarla hesaplanmasın.
	 */
	private static void sureliKayitlariTemizle(ServerPlayer oyuncu) {
		com.kuzencraft.sampiyonlar.stat.Runler.oyuncuTemizle(oyuncu.getUUID());
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.oyuncuTemizle(oyuncu.getUUID());
	}

	/**
	 * Şampiyon kodu hata verdi ({@link HataKalkani}): oyuncunun yetenek durumu (veri, yükler, beklemeler, yoldaş/tuzak:
	 * {@link Champion#birakildi}) sıfırlanır; seviye, eşya ve mana ({@link PlayerState#statlar}) kalır.
	 */
	public static void yetenekDurumunuSifirla(ServerPlayer oyuncu) {
		PlayerState eski = DURUMLAR.get(oyuncu.getUUID());
		if (eski == null) return;
		HataKalkani.calistir(eski.sampiyon.id() + ".birakildi", () -> eski.sampiyon.birakildi(oyuncu));
		Zamanlayici.temizle(oyuncu);
		ModelBayraklari.temizle(oyuncu);
		DURUMLAR.put(oyuncu.getUUID(), new PlayerState(eski));
		SON_GONDERILEN.remove(oyuncu.getUUID());
	}

	/** Çevrimdışı oyuncunun saklanan durumunu atar (maç bitti; geri gelince maç dışı durumla başlar). */
	public static void durumuAt(UUID oyuncu) {
		DURUMLAR.remove(oyuncu);
		SON_GONDERILEN.remove(oyuncu);
	}

	/** Oyuncunun güncel durumunu döndürür; şampiyon değiştiyse durumu sıfırlar. */
	public static PlayerState durum(ServerPlayer oyuncu) {
		Champion c = ChampionRegistry.get(oyuncu.getAttached(Sampiyonlar.SECILI_SAMPIYON));
		if (c == null) {
			DURUMLAR.remove(oyuncu.getUUID());
			return null;
		}
		PlayerState s = DURUMLAR.get(oyuncu.getUUID());
		if (s == null || s.sampiyon != c) {
			s = new PlayerState(c);
			DURUMLAR.put(oyuncu.getUUID(), s);
		}
		return s;
	}

	/** Oyuncu çevrimiçiyse ve bu şampiyonsa durumunu verir; değilse null. */
	public static PlayerState durumVarsa(ServerPlayer oyuncu, Champion c) {
		PlayerState s = DURUMLAR.get(oyuncu.getUUID());
		return s != null && s.sampiyon == c ? s : null;
	}

	public static void sampiyonSec(ServerPlayer oyuncu, Champion c) {
		PlayerState eski = DURUMLAR.get(oyuncu.getUUID());
		if (eski != null) {
			HataKalkani.calistir(eski.sampiyon.id() + ".birakildi", () -> eski.sampiyon.birakildi(oyuncu));
			Zamanlayici.temizle(oyuncu);
			ModelBayraklari.temizle(oyuncu);
			com.kuzencraft.sampiyonlar.stat.StatMotoru.birak(oyuncu);
			// Önceki şampiyonun kalkanı (ör. Taş Dev'in Granit Kalkanı) yenisine geçmesin
			oyuncu.setAbsorptionAmount(0);
		}
		sureliKayitlariTemizle(oyuncu);
		if (c == null) {
			oyuncu.removeAttached(Sampiyonlar.SECILI_SAMPIYON);
		} else {
			oyuncu.setAttached(Sampiyonlar.SECILI_SAMPIYON, c.id());
		}
		DURUMLAR.remove(oyuncu.getUUID());
		SON_GONDERILEN.remove(oyuncu.getUUID());
	}

	/**
	 * Oyuncunun şampiyon durumunu baştan kurar (şampiyon aynı kalır): önce {@link Champion#birakildi} (yoldaş, tuzak, kalıcı
	 * stat ayarları), sonra yeni {@link PlayerState} (veri, yükler, beklemeler, statlar). Maç başı/sonu ({@link MacTemizligi}).
	 */
	public static void durumuYenile(ServerPlayer oyuncu) {
		PlayerState eski = DURUMLAR.get(oyuncu.getUUID());
		if (eski != null) {
			HataKalkani.calistir(eski.sampiyon.id() + ".birakildi", () -> eski.sampiyon.birakildi(oyuncu));
			Zamanlayici.temizle(oyuncu);
			ModelBayraklari.temizle(oyuncu);
			com.kuzencraft.sampiyonlar.stat.StatMotoru.birak(oyuncu);
		}
		sureliKayitlariTemizle(oyuncu);
		DURUMLAR.remove(oyuncu.getUUID());
		SON_GONDERILEN.remove(oyuncu.getUUID());
	}

	public static void sayaclariSifirla(ServerPlayer oyuncu) {
		PlayerState s = durum(oyuncu);
		if (s != null) {
			Arrays.fill(s.sayaclar, 0);
		}
	}

	/** Basılı tutulabilen yeteneğin tuşu bırakıldı ({@link Champion#tutulabilir}). */
	public static void tusBirakildi(ServerPlayer oyuncu, int slot) {
		PlayerState s = durum(oyuncu);
		if (s == null || slot < 0 || slot > 3 || !s.sampiyon.tutulabilir(slot) || com.kuzencraft.sampiyonlar.mac.Izleyiciler.izleyiciMi(oyuncu)) return;
		Baglam.calistir(oyuncu, s.sampiyon.id() + ".tusBirakildi(" + slot + ")",
				() -> AtilmaEngeli.kullanimda(oyuncu, () -> s.sampiyon.tusBirakildi(oyuncu, s, slot)));
	}

	public static void useAbility(ServerPlayer oyuncu, YetenekKullanPayload p) {
		int slot = p.slot();
		if (slot < 0 || slot > 3 || !oyuncu.isAlive() || oyuncu.isSpectator()) return;
		if (com.kuzencraft.sampiyonlar.mac.Izleyiciler.izleyiciMi(oyuncu)) return; // maçın izleyicisi (hakem dahil) yetenek kullanamaz
		PlayerState s = durum(oyuncu);
		if (s == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.once_sec"));
			return;
		}
		Champion c = s.sampiyon;
		if (KitleKontrol.sersemMi(oyuncu)) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.sersem"));
			return;
		}
		if (KitleKontrol.susturulduMu(oyuncu)) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.susturuldu"));
			return;
		}
		if (SihirdarBuyuleri.isinlaniyor(oyuncu)) return; // Işınlanma kanalı/atılması sırasında bir şey yapılamaz
		if (c.temelBekleme(slot) == 0) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.pasif", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(c, slot)));
			return;
		}
		com.kuzencraft.sampiyonlar.stat.Statlar st = s.statlar;
		if (st != null && st.derece[slot] == 0) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.ogrenilmedi", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(c, slot)));
			return;
		}
		double manaBedeli = st == null ? 0 : com.kuzencraft.sampiyonlar.stat.StatMotoru.manaBedeli(s, slot);
		boolean tekrar = s.sayaclar[slot] > 0 && c.tekrarKullanilabilir(oyuncu, s, slot);
		if (st != null && !tekrar && st.veri.kaynak.bedelli() && st.mana < manaBedeli) {
			String ad = st.veri.kaynak == com.kuzencraft.sampiyonlar.stat.LolVeri.Kaynak.ENERJI ? "enerji" : "mana";
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.yetersiz_" + ad, (int) st.mana, (int) manaBedeli));
			return;
		}
		if (!tekrar && !CanBedeli.yeterli(oyuncu, s, slot)) { // can bedeli (json "kaynak": "CAN")
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.yetersiz_can", (int) oyuncu.getHealth(), (int) Math.ceil(CanBedeli.bedel(oyuncu, s, slot))));
			return;
		}
		if (s.sayaclar[slot] > 0 && !c.tekrarKullanilabilir(oyuncu, s, slot)) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek.hazir_degil",
					com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(c, slot), String.format("%.1f", s.sayaclar[slot] / 20.0)));
			return;
		}
		// LoL: köklü / yere bağlı birim hareket yeteneği (atılma, ışınlanma, sıçrama) kullanamaz; yetenek hiç çalışmaz,
		// bekleme ve bedel harcanmaz (wiki Root, Dash, Blink; AtilmaEngeli). Süren atılma kesilmez.
		String hareketEngeli = AtilmaEngeli.hareketEngeli(oyuncu);
		if (hareketEngeli != null && c.hareketYetenegi(oyuncu, s, slot)) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.yetenek." + hareketEngeli, com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(c, slot)));
			return;
		}
		if (!tekrar && HaritaHedefi.sor(oyuncu, c, slot)) return; // evrensel hedef: önce haritadan seçilir, bedel yok
		Vec3 yon = new Vec3(p.moveX(), 0, p.moveZ());
		if (!Double.isFinite(yon.x) || !Double.isFinite(yon.z) || yon.lengthSqr() < 1.0E-4) {
			yon = Vec3.ZERO;
		} else {
			yon = yon.normalize();
		}
		com.kuzencraft.sampiyonlar.mac.OlumOzeti.yetenekKullanildi(oyuncu, slot); // ölüm özeti: bu yeteneğin hasarı
		final Vec3 yonF = yon;
		boolean[] kullanildi = {false};
		// Bağlam: bu yetenekten gelen iyileştirme / kalkan (maç sonu) ve kalkan / kitle kontrol (rünler: Peri, Artçı Sarsıntı...) bu oyuncunun
		com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu.yetenekBasliyor(oyuncu, slot); // Ebedilik, Uzak Atış, Denetim
		Baglam.calistir(oyuncu, c.id() + ".kullan(" + slot + ")",
				() -> AtilmaEngeli.kullanimda(oyuncu, () -> kullanildi[0] = c.kullan(oyuncu, s, slot, yonF)));
		if (kullanildi[0]) {
			com.kuzencraft.sampiyonlar.mac.GeriCagir.iptal(oyuncu, "yetenek");
			if (slot == 3) com.kuzencraft.sampiyonlar.mac.EjderRuhu.ultiKullanildi(oyuncu); // Bulut ruhu
			if (!tekrar) { // tekrar basış (ikinci aşama) bedelsiz: yeterlilik de yukarıda yalnız ilk basışta sorulur
				if (st != null) st.mana = Math.max(0, st.mana - manaBedeli);
				CanBedeli.ode(oyuncu, s, slot);
			}
			com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.yetenekKullanildi(oyuncu, slot); // Büyü Kılıcı, Nefret Sisi
			// Yetenek hızı (eşyalar): bekleme × 100 / (100 + yetenek hızı); ultiye ayrıca ulti yetenek hızı (Kin Kitabı)
			double hiz = st == null ? 0 : st.bonus("yetenekHizi") + (slot == 3 ? st.bonus("ultiYetenekHizi") : st.bonus("temelYetenekHizi"));
			hiz += com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu.yetenekHiziEki(oyuncu, slot); // Denetim (Hükümdar Fermanı)
			int b = (int) Math.round(c.bekleme(slot, s) * Ayarlar.get().bekleme(c.id()) * 100 / (100 + hiz));
			s.sayaclar[slot] = b;
			s.maksSayaclar[slot] = b;
			// Başkaları kol sallamasını görür; oyuncunun kendisi birinci şahıs büyü animasyonunu oynatır
			oyuncu.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
			if (ServerPlayNetworking.canSend(oyuncu, EfektPayload.TYPE)) {
				ServerPlayNetworking.send(oyuncu, new EfektPayload(EfektPayload.BUYU, oyuncu.getId(), slot, 0, 0));
			}
			ModelAnimasyon.yayinla(oyuncu, slot, 0); // 3B model: yuvanın klibi (süre istemcide veriden)
		}
	}

	private static void tick(ServerPlayer oyuncu) {
		PlayerState s = durum(oyuncu);
		if (s != null) {
			for (int i = 0; i < 4; i++) {
				if (s.sayaclar[i] > 0) s.sayaclar[i]--;
			}
			com.kuzencraft.sampiyonlar.stat.EsyaPasifleriBuyucu.beklemeIlerlet(oyuncu, s.sayaclar); // Somut Mana
			if (oyuncu.isAlive() && !oyuncu.isSpectator()) { // maçta ölü = izleyici (isAlive doğru kalır)
				Baglam.icinde(oyuncu, () -> { // kalkan: init'teki "şampiyon tick"
					s.sampiyon.tick(oyuncu, s);
					Zamanlayici.calistir(oyuncu); // gecikmeli işler aynı bağlamda
				});
			} else {
				Zamanlayici.temizle(oyuncu); // ölü: bekleyen işler dirilince patlamasın
			}
			com.kuzencraft.sampiyonlar.stat.StatMotoru.tick(oyuncu, s);
		}
		senkronla(oyuncu, s);
	}

	private static void hasarSonrasi(LivingEntity hedef, DamageSource kaynak, float temelHasar, float alinanHasar, boolean engellendi) {
		if (!engellendi) com.kuzencraft.sampiyonlar.mac.Mac.hasarKaydi(hedef, kaynak);
		if (!engellendi) Katilim.hasar(hedef, kaynak);
		if (!engellendi && alinanHasar > 0) com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.hasarAldi(hedef);
		if (!engellendi) OlumIsareti.hasar(hedef, kaynak, alinanHasar);
		if (!engellendi && alinanHasar > 0 && hedef instanceof ServerPlayer vurulan) {
			com.kuzencraft.sampiyonlar.mac.GeriCagir.iptal(vurulan, "hasar");
		}
		if (!engellendi) {
			for (Champion c : ChampionRegistry.all()) {
				HataKalkani.calistir(c.id() + ".herhangiHasar", () -> c.herhangiHasar(hedef, kaynak, alinanHasar));
			}
		}
		if (engellendi || !(kaynak.getEntity() instanceof ServerPlayer oyuncu) || hedef == oyuncu) return;
		PlayerState s = durum(oyuncu);
		if (s == null || com.kuzencraft.sampiyonlar.stat.Hasar.yetenekAktif()) return;
		HataKalkani.oyuncu(oyuncu, s.sampiyon.id() + ".vurdu", () -> s.sampiyon.vurdu(oyuncu, s, hedef, kaynak, alinanHasar));
	}

	/**
	 * Şampiyonların ek hasar vermesi için: kaynağı oyuncu olan büyü hasarı uygular,
	 * ama bu hasar tekrar "isabet" sayılıp zincirleme tetiklenmez.
	 */
	public static void ekHasar(ServerPlayer oyuncu, PlayerState s, LivingEntity hedef, float miktar) {
		ekHasar(oyuncu, hedef, miktar);
	}

	/** Şu an bir yetenek hasarı mı uygulanıyor? (Yapılar yetenek hasarı almaz.) */
	public static boolean ekHasarAktif() {
		return com.kuzencraft.sampiyonlar.stat.Hasar.yetenekAktif();
	}

	/** Yetenek hasarı (LoL değeri, büyü hasarı); {@code vurdu} geri çağrılarını tekrar tetiklemez. */
	public static void ekHasar(ServerPlayer oyuncu, LivingEntity hedef, float miktar) {
		ekHasar(oyuncu, hedef, miktar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur.BUYU);
	}

	/** Yetenek hasarı, türüyle (fiziksel zırhla, büyü büyü direnciyle azalır; gerçek azalmaz). */
	public static void ekHasar(ServerPlayer oyuncu, LivingEntity hedef, double miktar, com.kuzencraft.sampiyonlar.stat.Hasar.Tur tur) {
		com.kuzencraft.sampiyonlar.stat.Hasar.yetenek(oyuncu, hedef, miktar, tur);
	}

	/** Görsel efekti oyuncunun kendisine ve onu görebilen herkese gönderir. */
	public static void efektYayinla(ServerPlayer kaynak, EfektPayload efekt) {
		if (ServerPlayNetworking.canSend(kaynak, EfektPayload.TYPE)) {
			ServerPlayNetworking.send(kaynak, efekt);
		}
		for (ServerPlayer izleyen : PlayerLookup.tracking(kaynak)) {
			if (izleyen != kaynak && ServerPlayNetworking.canSend(izleyen, EfektPayload.TYPE)) {
				ServerPlayNetworking.send(izleyen, efekt);
			}
		}
	}

	private static void senkronla(ServerPlayer oyuncu, PlayerState s) {
		DurumPayload p;
		if (s == null) {
			p = DurumPayload.BOS;
		} else {
			Champion c = s.sampiyon;
			p = new DurumPayload(c.id(),
					List.of(s.sayaclar[0], s.sayaclar[1], s.sayaclar[2], s.sayaclar[3]),
					List.of(s.maksSayaclar[0], s.maksSayaclar[1], s.maksSayaclar[2], s.maksSayaclar[3]),
					c.hudYuk(oyuncu, s), Arrays.stream(c.hudAktifSureler(s)).boxed().toList());
		}
		if (p.equals(SON_GONDERILEN.get(oyuncu.getUUID()))) return;
		if (!ServerPlayNetworking.canSend(oyuncu, DurumPayload.TYPE)) return;
		ServerPlayNetworking.send(oyuncu, p);
		SON_GONDERILEN.put(oyuncu.getUUID(), p);
	}

	static { com.kuzencraft.sampiyonlar.mac.MacDurumu.sunucuDurunca("AbilityManager", SON_GONDERILEN::clear); } // sıfırlama defteri: DURUMLAR: çıkışta (DISCONNECT) silinir; sunucu duruşunda maç sıfırı ondan önce çalışır
}
