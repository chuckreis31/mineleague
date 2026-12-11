package com.kuzencraft.sampiyonlar.mac;

import com.google.gson.JsonObject;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Kanal;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Botun yetenekleri, sihirdar büyüleri ve eşya etkinleri: hedefe yetenek ({@link #yetenekDene}), ulti kuralı, dosta yetenek,
 * kaçarken atılma, seviye puanı, Sıçrama/Tutuşturma, iksir ve eşya etkinleri; destek ortağı seçimi.
 */
final class BotYetenek {
	private final BotZeka z;
	private final Bot bot;
	private int esyaBekleme;
	/** {@link #evrenselDene} kanalı sürüyor. */
	private boolean evrenselKanal;

	BotYetenek(BotZeka z) {
		this.z = z;
		this.bot = z.bot;
	}

	private double ayar(String a) {
		return z.ayar(a);
	}

	/** Uygun bir yeteneği hedefe kullanır (karar başına en fazla bir tane). */
	boolean yetenekDene(LivingEntity hedef, PlayerState ps, Statlar st) {
		if (z.rastgele.nextDouble() > ayar("yetenekSans")) return false;
		Champion c = ps.sampiyon;
		int[] aktif = c.hudAktifSureler(ps);
		double d = z.kenarMesafe(hedef);
		double menzil = z.menzil(st);
		double canOrani = hedef.getHealth() / Math.max(1, hedef.getMaxHealth());
		for (int slot = 0; slot < 4; slot++) {
			if (slot == 3 && (c.evrenselHasar(ps, slot) > 0 || !ultiUygun(hedef, canOrani))) continue; // evrensel: evrenselDene
			if (!ps.ogrenildi(slot) || ps.sayaclar[slot] > 0 || c.temelBekleme(slot) == 0) continue; // dönüşümlüde derecenin yuvası
			if (st.veri.kaynak.bedelli() && st.mana < StatMotoru.manaBedeli(ps, slot)) continue;
			if (!z.ozel.yetenekOnay(slot, hedef, ps)) continue; // şampiyona özel kural (Dört Kurşun, Kart Falcısı)
			Nisan n = c.nisan(slot, ps);
			boolean uygun = switch (n.tur()) {
				case YOK -> d <= Math.max(menzil + 1.5, 4);
				case CIZGI, HEDEF -> d <= n.menzil() * 0.95;
				case ALAN -> d <= n.menzil() + n.genislik() * 0.5;
				case CEVRE -> d <= Math.max(n.genislik(), 2.5);
				case YON -> ayar("atilma") > 0 && d > menzil && d <= n.menzil() + menzil;
				case DUVAR -> d <= n.menzil() + 2;
				case DOST -> false;
			};
			if (!uygun) continue;
			z.bak(hedef, n.tur() == Nisan.Tur.ALAN);
			Vec3 yon = hedef.position().subtract(bot.position());
			if (kullan(ps, slot, new Vec3(yon.x, 0, yon.z))) return true;
		}
		return false;
	}

	/**
	 * Haritadaki herkese vuran ulti (Ağıt; geri bildirim #14). Hortlakken bedavadır: yaşayan rakip varsa hemen. Hayattayken
	 * yalnız güvendeyken ({@code tehlikeMesafe} içinde görünen rakip yok; kanal yerinde) ve görünen bir rakibi öldürecekse ya da
	 * canı {@code ulti} altında en az {@code ultiKalabalik} rakip görünüyorsa. Sisteki rakibin canını bilmez.
	 */
	boolean evrenselDene(BotAlgi a, boolean hortlak) {
		if (a.st.derece[3] == 0 || a.ps.sayaclar[3] > 0) return false;
		double ham = a.ps.sampiyon.evrenselHasar(a.ps, 3);
		if (ham <= 0) return false;
		if (!hortlak) {
			if (a.st.veri.kaynak.bedelli() && a.st.mana < StatMotoru.manaBedeli(a.ps, 3)) return false;
			if (BotAlgi.rakipYakininda(bot, a.rakipler, ayar("tehlikeMesafe"))) return false;
		}
		boolean at = false;
		int azCanli = 0;
		for (ServerPlayer p : Mac.katilimcilar(bot.level().getServer())) {
			if (p.level() != bot.level() || p.isSpectator() || !p.isAlive() || Mac.oluMu(p) || a.takim.equals(Takimlar.takimi(p))) continue;
			if (com.kuzencraft.sampiyonlar.champion.Dokunulmazlik.aktif(p) || com.kuzencraft.sampiyonlar.champion.Olumsuzluk.aktif(p)) continue;
			if (hortlak) {
				at = true;
				break;
			}
			if (!BotAlgi.gorunur(a.takim, p)) continue;
			Statlar hs = com.kuzencraft.sampiyonlar.stat.Hasar.statlar(p);
			if (hs == null) continue;
			if (p.getHealth() + p.getAbsorptionAmount() <= com.kuzencraft.sampiyonlar.stat.Hasar.azalt(ham, hs.buyuDirenci())) at = true;
			if (p.getHealth() < p.getMaxHealth() * ayar("ulti")) azCanli++;
		}
		if (!at && (hortlak || azCanli < z.ayarInt("ultiKalabalik"))) return false;
		if (!hortlak && z.rastgele.nextDouble() > ayar("yetenekSans")) return false;
		z.dur();
		if (!kullan(a.ps, 3, Vec3.ZERO)) return false;
		evrenselKanal = true;
		return true;
	}

	/** {@link #evrenselDene} ultisinin kanalı sürüyor mu (bot bu sırada yürümez, başka iş yapmaz)? */
	boolean evrenselKanalda() {
		if (evrenselKanal && !Kanal.aktif(bot)) evrenselKanal = false;
		return evrenselKanal;
	}

	/** Öğrenilmiş, hazır ve manası yeten hedefli/çizgi/alan yeteneklerinin en uzun menzili (ulti hariç). */
	double yetenekMenzili(PlayerState ps, Statlar st) {
		Champion c = ps.sampiyon;
		int[] aktif = c.hudAktifSureler(ps);
		double en = 0;
		for (int slot = 0; slot < 3; slot++) {
			if (st.derece[slot] == 0 || ps.sayaclar[slot] > 0 || c.temelBekleme(slot) == 0) continue;
			if (st.veri.kaynak.bedelli() && st.mana < StatMotoru.manaBedeli(ps, slot)) continue;
			Nisan n = c.nisan(slot, ps);
			if (n.tur() == Nisan.Tur.CIZGI || n.tur() == Nisan.Tur.HEDEF || n.tur() == Nisan.Tur.ALAN) en = Math.max(en, n.menzil() * 0.9);
		}
		return en;
	}

	/** Kaçarken bir atılma (YON) yeteneği varsa {@code yon}'e kullanır. */
	void atil(PlayerState ps, Statlar st, Vec3 yon) {
		Champion c = ps.sampiyon;
		int[] aktif = c.hudAktifSureler(ps);
		for (int slot = 0; slot < 3; slot++) {
			if (st.derece[slot] == 0 || ps.sayaclar[slot] > 0 || c.temelBekleme(slot) == 0) continue;
			if (c.nisan(slot, ps).tur() != Nisan.Tur.YON) continue;
			if (st.veri.kaynak.bedelli() && st.mana < StatMotoru.manaBedeli(ps, slot)) continue;
			bot.setYRot(BotZeka.aciYaw(yon));
			bot.setXRot(0);
			if (kullan(ps, slot, yon)) return;
		}
	}

	boolean kullan(PlayerState ps, int slot, Vec3 yon) {
		Vec3 y = yon.lengthSqr() < 1.0E-6 ? Vec3.ZERO : yon.normalize();
		int once = ps.sayaclar[slot];
		AbilityManager.useAbility(bot, new YetenekKullanPayload(slot, (float) y.x, (float) y.z));
		// Basılı tutulabilen yetenek (Champion.tutulabilir): bot tuşa basıp hemen bırakır (dokunma biçimi)
		if (ps.sampiyon.tutulabilir(slot)) AbilityManager.tusBirakildi(bot, slot);
		if (ps.sayaclar[slot] > 0 && ps.sayaclar[slot] != once) {
			z.yetenekSayisi++;
			return true;
		}
		return false;
	}

	/**
	 * Seviye puanı (Ar-Ge 4, 1.1): önce öğrenilmemiş Q/W/E birer kez (1-3. seviye), sonra ulti > ana > ikinci > üçüncü.
	 * Sıra şampiyona göre {@code botlar.json} "dereceSirasi" (yoksa "varsayilan": Q > W > E).
	 */
	void dereceArtir(PlayerState ps, Statlar st) {
		int[] sira = dereceSirasi(ps.sampiyon);
		while (st.puan > 0) {
			boolean artti = false;
			for (int slot = 0; slot < 3 && !artti; slot++) {
				if (st.derece[slot] == 0 && StatMotoru.dereceArtir(bot, st, slot) == null) artti = true;
			}
			for (int i = -1; i < sira.length && !artti; i++) {
				if (StatMotoru.dereceArtir(bot, st, i < 0 ? 3 : sira[i]) == null) artti = true;
			}
			if (!artti) return;
		}
	}

	private static int[] dereceSirasi(Champion c) {
		JsonObject d = Botlar.veri().getAsJsonObject("dereceSirasi");
		var a = d.has(c.id()) ? d.getAsJsonArray(c.id()) : d.getAsJsonArray("varsayilan");
		int[] l = new int[a.size()];
		for (int i = 0; i < l.length; i++) l[i] = a.get(i).getAsInt();
		return l;
	}

	/**
	 * Ulti kuralı (Ar-Ge 4, 1.2): kampa, minyona, yapıya ulti yok. Öldürme eşiğinde ({@code ulti}) herkes; tank/destek ayrıca
	 * hedefin çevresinde ({@code ultiYaricap}) {@code ultiKalabalik} rakip varken ya da dostu yanında dövüşürken (açılış);
	 * diğerleri kalabalık dövüşte dostu yanındayken.
	 */
	private boolean ultiUygun(LivingEntity hedef, double canOrani) {
		if (!(hedef instanceof ServerPlayer)) return false;
		if (canOrani < ayar("ulti")) return true;
		String takim = Takimlar.takimi(bot);
		int rakip = 0;
		for (ServerPlayer p : bot.level().getEntitiesOfClass(ServerPlayer.class, hedef.getBoundingBox().inflate(ayar("ultiYaricap")))) {
			if (Mac.katilimciMi(p) && !Mac.oluMu(p) && !p.isSpectator() && !takim.equals(Takimlar.takimi(p)) && BotAlgi.gorunur(takim, p)) rakip++;
		}
		boolean dost = z.savas.dostYakin(hedef);
		PlayerState ps = AbilityManager.durum(bot);
		String tur = ps == null || ps.sampiyon == null ? "" : Botlar.tur(ps.sampiyon);
		if ("tank".equals(tur) || "destek".equals(tur)) {
			// Açılış (K2): öldürme girişimindeki hedefe ulti (1v1'de de)
			if (z.savas.takasOldur && z.savas.takasHedefi == hedef && canOrani < ayar("ultiTank")) return true;
			return rakip >= z.ayarInt("ultiKalabalik") || dost;
		}
		return rakip >= z.ayarInt("ultiKalabalik") && dost;
	}

	/**
	 * DOST nişanlı yetenekler (iyileştirme, kalkan, dosta atılma; Ar-Ge 4, 1.3): menzildeki canı en düşük dost şampiyona,
	 * canı {@code dostCan} altındaysa; ulti ise canı {@code dostUltiCan} altında ve yanında rakip varken.
	 */
	void dostYetenekDene(PlayerState ps, Statlar st, List<ServerPlayer> rakipler) {
		Champion c = ps.sampiyon;
		int[] aktif = c.hudAktifSureler(ps);
		String takim = Takimlar.takimi(bot);
		for (int slot = 0; slot < 4; slot++) {
			if (st.derece[slot] == 0 || ps.sayaclar[slot] > 0 || c.temelBekleme(slot) == 0) continue;
			Nisan n = c.nisan(slot, ps);
			if (n.tur() != Nisan.Tur.DOST) continue;
			if (st.veri.kaynak.bedelli() && st.mana < StatMotoru.manaBedeli(ps, slot)) continue;
			double esik = slot == 3 ? ayar("dostUltiCan") : ayar("dostCan");
			ServerPlayer en = null;
			for (ServerPlayer p : Mac.katilimcilar(bot.level().getServer())) {
				if (p == bot || Mac.oluMu(p) || p.isSpectator() || !takim.equals(Takimlar.takimi(p))) continue;
				if (z.kenarMesafe(p) > n.menzil() * 0.95) continue;
				double po = p.getHealth() / Math.max(1, p.getMaxHealth());
				if (po >= esik) continue;
				if (slot == 3 && !BotAlgi.rakipYakininda(p, rakipler, 10)) continue;
				if (en == null || po < en.getHealth() / Math.max(1, en.getMaxHealth())) en = p;
			}
			if (en == null || z.rastgele.nextDouble() > ayar("yetenekSans")) continue;
			z.bak(en, false);
			Vec3 yon = en.position().subtract(bot.position());
			final int yuva = slot;
			boolean[] oldu = {false};
			// Seçtiği dostu açıkça verir: evrensel yetenek hedefi kendi seçmez
			com.kuzencraft.sampiyonlar.champion.HaritaHedefi.secili(bot, en, () -> oldu[0] = kullan(ps, yuva, new Vec3(yon.x, 0, yon.z)));
			if (oldu[0]) {
				z.dostYetenekSayisi++;
				return;
			}
		}
	}

	/**
	 * Destek rolünün ortağı: koridorda (çizgiye 12 bloktan yakın), {@code destekOrtakMenzil} içindeki dost şampiyon;
	 * alt koridor botu / gerçek oyuncu önce. Yoksa (ortak üste, ölü) destek tek başına koridor oynar.
	 */
	ServerPlayer destekOrtagi(List<Vec3> yol) {
		if (!"destek".equals(z.rol)) return null;
		String takim = Takimlar.takimi(bot);
		ServerPlayer en = null;
		double enPuan = Double.MAX_VALUE;
		for (ServerPlayer p : Mac.katilimcilar(bot.level().getServer())) {
			if (p == bot || Mac.oluMu(p) || p.isSpectator() || !p.isAlive() || !takim.equals(Takimlar.takimi(p))) continue;
			double d = BotAlgi.yatay(p.position(), bot.position());
			if (d > ayar("destekOrtakMenzil") || Dukkan.dukkanda(p)) continue;
			if (BotAlgi.yatay(z.hareket.nokta(yol, BotHareket.ilerleme(yol, p.position())), p.position()) > 12) continue;
			boolean asil = !(p instanceof Bot b) || "alt".equals(b.zeka().rol());
			double puan = d - (asil ? 1000 : 0);
			if (puan < enPuan) {
				enPuan = puan;
				en = p;
			}
		}
		return en;
	}

	// --- Eşya etkinleri ------------------------------------------------------------------------------------

	/**
	 * İksir ve eşya etkinleri (Ar-Ge 4, 1.4): can {@code iksirCan} altındaysa iksir; Zaman Durdurma canım {@code esyaCan}
	 * altında ve rakip yanımdayken; Şok Dalgası rakip yarıçaptayken; Madalyon/Kurtuluş canı {@code dostCan}/{@code dostUltiCan}
	 * altındaki dost (ben dahil) rakiple dövüşürken.
	 */
	void esyaKullan(double oran, List<ServerPlayer> rakipler) {
		if (z.sayac < esyaBekleme) return;
		Mac.Istatistik s = Mac.istatistik(bot);
		if (s == null) return;
		boolean tehlike = BotAlgi.rakipYakininda(bot, rakipler, 10);
		for (int yuva = 0; yuva < s.esyalar.size() && yuva < Dukkan.yuvaSayisi(); yuva++) {
			String id = s.esyalar.get(yuva);
			if (id.isEmpty()) continue;
			JsonObject ej = com.kuzencraft.sampiyonlar.stat.LolVeri.esya(id);
			if ("can_iksiri".equals(id) || ej != null && ej.has("dolanIksir")) { // Doldurulabilir İksir de iksir
				if (oran < ayar("iksirCan") && Dukkan.kullan(bot, yuva) == null) {
					z.iksirSayisi++;
					esyaBekleme = z.sayac + 20;
					return;
				}
				continue;
			}
			JsonObject e = ej;
			if (e == null || !e.has("aktif") || com.kuzencraft.sampiyonlar.stat.EsyaPasifleri.aktifBekleme(bot, id) > 0) continue;
			JsonObject a = e.getAsJsonObject("aktif");
			boolean kullan = switch (a.get("tip").getAsString()) {
				case "zamanDurdur" -> oran < ayar("esyaCan") && tehlike;
				case "hidraDalgasi", "hilal" -> BotAlgi.rakipYakininda(bot, rakipler, com.kuzencraft.sampiyonlar.stat.LolVeri.blok(a.get("yaricap").getAsDouble())); // Hidralar
				case "yavaslatmaDalgasi" -> BotAlgi.rakipYakininda(bot, rakipler, com.kuzencraft.sampiyonlar.stat.LolVeri.blok(a.get("yaricap").getAsDouble()));
				case "madalyon" -> dostTehlikede(rakipler, com.kuzencraft.sampiyonlar.stat.LolVeri.blok(a.get("yaricap").getAsDouble()), ayar("dostCan")) != null;
				case "kurtulus" -> {
					LivingEntity d = dostTehlikede(rakipler, Math.min(30, com.kuzencraft.sampiyonlar.stat.LolVeri.blok(a.get("menzil").getAsDouble())), ayar("dostUltiCan"));
					if (d == null) yield false;
					if (d == bot) bot.setXRot(90); // kendi ayağının dibine
					else z.bak(d, true);
					yield true;
				}
				case "and" -> { // Şövalye Andı: Layık'ı yoksa yakındaki dost şampiyona bağlan
					LivingEntity l = com.kuzencraft.sampiyonlar.stat.EsyaPasifleriTank.layik(bot);
					if (l != null && l.isAlive()) yield false;
					ServerPlayer d = enYakinDost(com.kuzencraft.sampiyonlar.stat.LolVeri.blok(a.get("menzil").getAsDouble()) * 0.8);
					if (d == null) yield false;
					z.bak(d, true);
					yield true;
				}
				// Büyücü / destek etkinleri (M5): savaşta hız ve Somut Mana; menzildeki rakibe Şimşek / Roket; tehlikedeki dosta Arıt
				case "savasMarsi", "somutMana" -> tehlike;
				case "simsek", "roketKusagi" -> {
					double m = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(a.get("simsek".equals(a.get("tip").getAsString()) ? "menzil" : "atilma").getAsDouble()) * 0.9;
					ServerPlayer r = enYakinRakip(rakipler, "roketKusagi".equals(a.get("tip").getAsString()) ? m * 3 : m);
					if (r == null || "roketKusagi".equals(a.get("tip").getAsString()) && oran < ayar("esyaCan")) yield false;
					z.bak(r, true);
					yield true;
				}
				case "arit" -> {
					ServerPlayer d = dostTehlikede(rakipler, com.kuzencraft.sampiyonlar.stat.LolVeri.blok(a.get("menzil").getAsDouble()), ayar("dostCan"));
					if (d == null) yield false;
					if (d != bot) z.bak(d, true);
					yield true;
				}
				default -> false;
			};
			if (kullan && Dukkan.kullan(bot, yuva) == null) {
				z.esyaSayisi++;
				esyaBekleme = z.sayac + 20;
				return;
			}
		}
	}

	/** {@code r} blok içindeki en yakın canlı dost şampiyon (ben hariç) ya da null. */
	private ServerPlayer enYakinDost(double r) {
		String takim = Takimlar.takimi(bot);
		ServerPlayer en = null;
		for (ServerPlayer p : Mac.katilimcilar(bot.level().getServer())) {
			if (p == bot || Mac.oluMu(p) || p.isSpectator() || !takim.equals(Takimlar.takimi(p))) continue;
			double m = BotAlgi.yatay(p.position(), bot.position());
			if (m <= r && (en == null || m < BotAlgi.yatay(en.position(), bot.position()))) en = p;
		}
		return en;
	}

	/** {@code r} blok içindeki en yakın canlı rakip şampiyon ya da null. */
	private ServerPlayer enYakinRakip(List<ServerPlayer> rakipler, double r) {
		ServerPlayer en = null;
		for (ServerPlayer p : rakipler) {
			if (Mac.oluMu(p) || p.isSpectator()) continue;
			double m = BotAlgi.yatay(p.position(), bot.position());
			if (m <= r && (en == null || m < BotAlgi.yatay(en.position(), bot.position()))) en = p;
		}
		return en;
	}

	/** {@code r} blok içinde canı {@code esik} altında, yanında rakip olan dost şampiyon (ben dahil; en düşük canlı). */
	private ServerPlayer dostTehlikede(List<ServerPlayer> rakipler, double r, double esik) {
		String takim = Takimlar.takimi(bot);
		ServerPlayer en = null;
		for (ServerPlayer p : Mac.katilimcilar(bot.level().getServer())) {
			if (Mac.oluMu(p) || p.isSpectator() || !takim.equals(Takimlar.takimi(p)) || BotAlgi.yatay(p.position(), bot.position()) > r) continue;
			double po = p.getHealth() / Math.max(1, p.getMaxHealth());
			if (po >= esik || !BotAlgi.rakipYakininda(p, rakipler, 10)) continue;
			if (en == null || po < en.getHealth() / Math.max(1, en.getMaxHealth())) en = p;
		}
		return en;
	}

	// --- Sihirdar büyüleri (öldürme / kaçış) ----------------------------------------------------------------

	/**
	 * Üsten koridora Işınlanma (üst koridorun büyüsü): üste alışveriş/iyileşme bitti ({@code isinlanmaCan}), maç
	 * {@code isinlanmaDakika}'yı geçti, koridorun en öndeki dost kulesi (Serbest Işınlanma'da en öndeki dost minyon da) en az
	 * {@code isinlanmaMesafe} blok uzakta ve çevresinde ({@code isinlanmaRakip}) görünen rakip şampiyon yok. Hedef, haritadan
	 * seçen oyuncuyla aynı kapıdan geçer ({@code SihirdarBuyuleri.haritadanIsinlan}).
	 * @return kanal başladı
	 */
	boolean isinlanmaDene(BotAlgi a) {
		if ("orman".equals(z.rol) || !Dukkan.dukkanda(bot) || a.oran < buyuAyar("isinlanmaCan") || !buyuHazir("isinlanma")) return false;
		if (Mac.oyunSuresi() < buyuAyar("isinlanmaDakika") * 1200) return false;
		if (a.gorev.tur() == BotTakim.GorevTuru.SAVUN || a.gorev.epik()) return false; // görev üste ya da çukurda
		LivingEntity hedef = isinlanmaHedefi(a, SihirdarBuyuleri.serbestMi(bot));
		if (hedef == null) return false;
		String[] b = SihirdarBuyuleri.secili(bot);
		SihirdarBuyuleri.haritadanIsinlan(bot, "isinlanma".equals(b[0]) ? 0 : 1, hedef.getId());
		if (!SihirdarBuyuleri.isinlaniyor(bot)) return false;
		z.buyuSayisi++;
		return true;
	}

	/**
	 * Koridorun en öndeki güvenli dost kulesi (ve {@code minyonDahil} ise dost minyonu): ışınlanma varışı. Bota en az
	 * {@code isinlanmaMesafe} blok uzakta değilse ya da yoksa null. Büyü ve Kart Falcısı'nın Yol Falı ({@link BotOzel}) paylaşır.
	 */
	LivingEntity isinlanmaHedefi(BotAlgi a, boolean minyonDahil) {
		String koridor = z.hareket.koridor();
		LivingEntity hedef = null;
		double onde = -1;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!(y instanceof Kule k) || !k.isAlive() || !koridor.equals(k.koridor) || !a.takim.equals(k.takim())) continue;
			double i = BotHareket.ilerleme(a.yol, k.position());
			if (i > onde && guvenliVaris(a, k)) {
				onde = i;
				hedef = k;
			}
		}
		if (minyonDahil) {
			for (Minyon m : Minyonlar.canli()) {
				if (!m.isAlive() || !koridor.equals(m.koridor) || !a.takim.equals(m.takim())) continue;
				double i = BotHareket.ilerleme(a.yol, m.position());
				if (i > onde && guvenliVaris(a, m)) {
					onde = i;
					hedef = m;
				}
			}
		}
		if (hedef == null || BotAlgi.yatay(bot.position(), hedef.position()) < buyuAyar("isinlanmaMesafe")) return null;
		return hedef;
	}

	/** Varışta beni bekleyen yok: rakip kulesinin menzili dışında, yakınında takımımın gördüğü rakip şampiyon yok. */
	private boolean guvenliVaris(BotAlgi a, LivingEntity hedef) {
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && k.isAlive() && !a.takim.equals(k.takim())
					&& BotAlgi.yatay(k.position(), hedef.position()) < k.menzil() + 2) return false;
		}
		for (ServerPlayer p : Mac.katilimcilar(bot.level().getServer())) {
			if (Mac.oluMu(p) || p.isSpectator() || a.takim.equals(Takimlar.takimi(p)) || !BotAlgi.gorunur(a.takim, p)) continue;
			if (BotAlgi.yatay(p.position(), hedef.position()) < buyuAyar("isinlanmaRakip")) return false;
		}
		return true;
	}

	static double buyuAyar(String a) {
		return Botlar.veri().getAsJsonObject("buyuler").get(a).getAsDouble();
	}

	boolean buyuHazir(String id) {
		String[] b = SihirdarBuyuleri.secili(bot);
		for (int i = 0; i < 2; i++) if (b[i].equals(id) && SihirdarBuyuleri.kalanTick(bot, i) <= 0) return true;
		return false;
	}

	/** Büyüyü kullanır: yön verilmişse o yöne bakarak, yoksa hedefe bakarak. @return kullanıldı mı */
	boolean buyuKullan(String id, Vec3 yon, LivingEntity hedef) {
		if (ayar("atilma") <= 0 || !buyuHazir(id)) return false;
		String[] b = SihirdarBuyuleri.secili(bot);
		int yuva = b[0].equals(id) ? 0 : 1;
		if (hedef != null) z.bak(hedef, false);
		else if (yon != null) {
			bot.setYRot(BotZeka.aciYaw(yon));
			bot.setYHeadRot(bot.getYRot());
			bot.setXRot(0);
		}
		SihirdarBuyuleri.kullan(bot, yuva);
		if (SihirdarBuyuleri.kalanTick(bot, yuva) > 0) {
			z.buyuSayisi++;
			return true;
		}
		return false;
	}

	/**
	 * Öldürme girişiminde: Tutuşturma canı {@code tutusturmaCan} altındaki menzildeki rakibe; Sıçrama canı
	 * {@code sicramaCan} altında, saldırı menzilimin hemen dışına kaçan rakibe (arayı kapatmak için).
	 */
	void buyuDene(LivingEntity h, Statlar st) {
		buyuKurtar(h);
		if (!(h instanceof ServerPlayer)) return;
		if (h.getHealth() / Math.max(1, h.getMaxHealth()) < buyuAyar("bitkinlikCan") && buyuHazir("bitkinlik")
				&& z.kenarMesafe(h) <= com.kuzencraft.sampiyonlar.stat.LolVeri.blok(SihirdarBuyuleri.buyu("bitkinlik").get("menzil").getAsDouble()) * 0.9) {
			buyuKullan("bitkinlik", null, h);
		}
		double hOran = h.getHealth() / Math.max(1, h.getMaxHealth());
		double d = z.kenarMesafe(h);
		if (hOran < buyuAyar("tutusturmaCan") && buyuHazir("tutusturma")
				&& d <= com.kuzencraft.sampiyonlar.stat.LolVeri.blok(SihirdarBuyuleri.buyu("tutusturma").get("menzil").getAsDouble()) * 0.9) {
			buyuKullan("tutusturma", null, h);
			return;
		}
		double sicra = com.kuzencraft.sampiyonlar.stat.LolVeri.blok(SihirdarBuyuleri.buyu("sicrama").get("menzil").getAsDouble());
		if (hOran < buyuAyar("sicramaCan") && d > z.menzil(st) + 0.5 && d <= z.menzil(st) + sicra * 0.8) {
			Vec3 yon = h.position().subtract(bot.position());
			buyuKullan("sicrama", new Vec3(yon.x, 0, yon.z), null);
		}
	}

	/** Canım azken yakında rakip varsa Şifa/Bariyer (ve Hayalet) kullanır. */
	void buyuKurtar(LivingEntity rakip) {
		if (rakip == null || bot.getHealth() / Math.max(1, bot.getMaxHealth()) >= buyuAyar("kurtarmaCan")
				|| rakip.distanceTo(bot) > buyuAyar("kurtarmaMesafe")) return;
		for (String id : new String[] {"bariyer", "iyilestirme", "hayalet"}) {
			if (buyuHazir(id) && buyuKullan(id, null, null)) return;
		}
	}
}
