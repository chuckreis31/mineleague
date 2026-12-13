package com.kuzencraft.sampiyonlar.mac;

import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Botun yürümesi ve koridor geometrisi. Kararlar yürüme hedefini ({@link BotZeka#hedefNokta}, {@link BotZeka#durma})
 * yazar; {@link #hareket} her tick o noktaya WASD girdisi verir. Yürüme: vanilla yol bulucu (görünmez yardımcı zombi,
 * minyonlarla aynı) + düz sürüş; uzak hedefe / takılınca yol ağı ({@link YolAgi}); uzun süre takılırsa koridordaki bir
 * sonraki noktaya alınır. Koridor konum kararları da burada: kaçış ({@link #kac}), geri gitme, dalganın arkasında durma.
 */
final class BotHareket {
	private final BotZeka z;
	private final Bot bot;

	// Yol
	List<Vec3> yol;
	private int yolIndeks, yolTazele;
	private Vec3 yolHedefi;
	// Takılma
	private Vec3 sonKonum;
	int takilma;
	/** Testler (BotOlcumTest): gerçekleşen kurtarma ışınlanması sayısı ve sonuncusunun yeri/durumu; ağ düğümü kapatma sayısı. */
	int kurtarma, dugumKapatma;
	String sonKurtarma, sonDugumKapatma;
	private Vec3 sonAra, oncekiTick;
	// Yol ağı (Ar-Ge 4, 2.1): uzak hedefe / takılınca ağ rotası
	private List<Vec3> agRota;
	private Vec3 agHedef, agAra;
	private int agTazele, agZorla;

	BotHareket(BotZeka z) {
		this.z = z;
		this.bot = z.bot;
	}

	// --- Koridor konumu (karar) ----------------------------------------------------------------------------

	void kac(List<Vec3> yol, double oran, List<ServerPlayer> rakipler, List<Minyon> rakipMinyon, List<Kule> rakipKule,
			PlayerState ps, Statlar st) {
		if (Dukkan.dukkanda(bot)) {
			if (oran >= 0.9 || MacModu.aram()) { // ARAM: fıskiye yenilemez, beklemek boşuna
				z.geriCekil = false;
				return;
			}
			z.durum = "usde";
			z.dur();
			return;
		}
		z.durum = "kacis";
		boolean tehlike = tehlikede(rakipler, rakipMinyon, rakipKule);
		ServerPlayer yakin = null;
		for (ServerPlayer p : rakipler) if (yakin == null || p.distanceTo(bot) < yakin.distanceTo(bot)) yakin = p;
		if (!tehlike && !GeriCagir.kapali()) {
			GeriCagir.baslat(bot);
			if (GeriCagir.kanalda(bot)) {
				z.durum = "geri_cagir";
				z.dur();
				return;
			}
		}
		// Orta zorluk: yakındaki rakipten atılmayla kaç
		if (yakin != null && z.ayar("atilma") > 0 && yakin.distanceTo(bot) < 8) {
			Vec3 uzak = bot.position().subtract(yakin.position());
			z.yetenek.atil(ps, st, new Vec3(uzak.x, 0, uzak.z));
			z.yetenek.buyuKurtar(yakin);
			// Çok yakında ve can çok azsa Sıçrama ile kaç
			if (yakin.distanceTo(bot) < 5 && oran < BotYetenek.buyuAyar("kacisSicramaCan")) z.yetenek.buyuKullan("sicrama", new Vec3(uzak.x, 0, uzak.z), null);
		}
		Vec3 us = usKonumu();
		if (z.ormanci()) yol = enYakinKoridor();
		double ilerleme = ilerleme(yol, bot.position());
		z.hedefNokta = ilerleme > 25 ? nokta(yol, ilerleme - 25) : us;
		z.durma = 1.5;
	}

	/** Kaçış tehlikesi: son 3 sn'de hasar aldım, 14 blokta rakip şampiyon, 7 blokta rakip minyon ya da rakip kulesi menzilindeyim. */
	boolean tehlikede(List<ServerPlayer> rakipler, List<Minyon> rakipMinyon, List<Kule> rakipKule) {
		if (z.sayac - z.sonHasar < 60) return true;
		for (ServerPlayer p : rakipler) if (p.distanceTo(bot) < 14) return true;
		for (Minyon m : rakipMinyon) if (m.distanceTo(bot) < 7) return true;
		for (Kule k : rakipKule) if (k.menzilde(bot)) return true;
		return false;
	}

	/**
	 * Kendi koridorunda geriye (kendi üssüne doğru), tehdidin {@code mesafe} kadar gerisine. Koridor ilerlemesi tek başına
	 * yetmez: tehdit yandaysa ya da peşimden yürüyorsa nokta onun menzilinde kalır, bot orada durup dövülürdü
	 * (BotTakasTest "geri" + yerinde). Tehdide düz mesafem hâlâ {@code mesafe}'den azsa en az birkaç blok daha geri.
	 */
	void geriGit(List<Vec3> yol, double mesafe, LivingEntity tehdit) {
		double hedef = Math.max(0, ilerleme(yol, tehdit.position()) - mesafe);
		if (BotAlgi.yatay(bot.position(), tehdit.position()) - (bot.getBbWidth() + tehdit.getBbWidth()) / 2 < mesafe) {
			hedef = Math.min(hedef, Math.max(0, ilerleme(yol, bot.position()) - 3));
		}
		z.hedefNokta = nokta(yol, hedef);
		z.durma = 1;
	}

	/** @param ekGeri dalganın normalden bu kadar daha arkasında dur (takastan sonra çekilme) */
	void koridordaDur(List<Vec3> yol, List<Minyon> dostMinyon, double menzil, double ekGeri) {
		if (ekGeri == 0) z.durum = "koridor";
		String takim = Takimlar.takimi(bot);
		String koridor = koridor();
		double geri = (menzil > 4 ? 6 : 3.5) + ekGeri;
		double onde = -1;
		List<Minyon> koridordakiler = new ArrayList<>();
		for (Minyon m : Minyonlar.canli()) {
			if (!m.isAlive() || !takim.equals(m.takim()) || !koridor.equals(m.koridor)) continue;
			koridordakiler.add(m);
			onde = Math.max(onde, ilerleme(yol, m.position()));
		}
		// En öndeki kendi kulesi
		double kule = -1;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && k.isAlive() && koridor.equals(k.koridor) && k.getTeam() != null && takim.equals(k.getTeam().getName())) {
				kule = Math.max(kule, ilerleme(yol, k.position()));
			}
		}
		double kuleArkasi = kule >= 0 ? kule - z.ayar("kuleArkasi") : 15;
		// Dalga yok: kulenin biraz arkası. Dalga var: arkasında; ama yeni dalga üste doğmuşsa (öndeki minyon kulenin
		// gerisinde) üsse kadar geri yürümez, kulenin arkasında bekler (B3 kelepçe)
		double hedefIlerleme = onde >= 0 ? Math.max(onde - geri, kuleArkasi) : kuleArkasi;
		double benim = ilerleme(yol, bot.position());
		// Kuşatmada (takım görevi itme): dalga kulede öldü / yenisi gelmedi → üsse dönme, rakip kulesinin menzili dışında bekle
		if (z.dalgaBekle && ekGeri == 0 && (onde < 0 || onde < benim - 10) && hedefIlerleme < benim) hedefIlerleme = benim;
		// Grup hedefi minyonsuz vurulabilen yapı (açılmış nexus): dalgayı bekleme, koridor boyunca saldırı menziline kadar yürü
		// (gövdesinin kenarından ölçülür: nexusun içine / bariyer halkasına yürümez)
		if (z.dalgasizHedef != null && ekGeri == 0) {
			hedefIlerleme = Math.max(hedefIlerleme, ilerleme(yol, z.dalgasizHedef.position()) - z.dalgasizHedef.getBbWidth() / 2 - menzil * 0.8);
		}
		// Destek: ortağının (nişancı) biraz arkasında, yanında dur
		if (z.ortak != null) hedefIlerleme = ilerleme(yol, z.ortak.position()) - z.ayar("destekGeri") - ekGeri;
		// Rakip kulesi: dostu (minyonu) altında değilse menzile girme
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (!(y instanceof Kule k) || !k.isAlive() || k.getTeam() == null || takim.equals(k.getTeam().getName())) continue;
			if (k.koridor != null && !koridor.equals(k.koridor)) continue;
			double kp = ilerleme(yol, k.position());
			double sinir = kp - k.menzil() - 2;
			if (hedefIlerleme > sinir && !BotAlgi.dostAltinda(k, koridordakiler)) hedefIlerleme = sinir;
		}
		// Uzaktaysa koridoru izleyerek parça parça ilerle (yol bulucu en fazla ~40 blok bakar)
		double adim = Math.max(0, Math.min(hedefIlerleme, benim + 30));
		if (hedefIlerleme < benim) adim = Math.max(0, Math.max(hedefIlerleme, benim - 30));
		z.hedefNokta = nokta(yol, adim);
		z.durma = Math.abs(adim - hedefIlerleme) < 0.5 ? 1.5 : 0.8;
	}

	/** Rakip, koridordaki dost dalgamızın önünde mi (peşine düşmek dalgayı bırakıp rakip tarafa yürümek olur)? */
	boolean dalganinOnunde(LivingEntity e) {
		List<Vec3> yol = koridorYolu();
		return ilerleme(yol, e.position()) > dalgaOnu(yol) + 2;
	}

	/** Koridordaki en öndeki dost minyonun ilerlemesi (dalga yoksa en öndeki dost kule). */
	private double dalgaOnu(List<Vec3> yol) {
		String takim = Takimlar.takimi(bot);
		String koridor = koridor();
		double onde = -1;
		for (Minyon m : Minyonlar.canli()) {
			if (m.isAlive() && takim.equals(m.takim()) && koridor.equals(m.koridor)) onde = Math.max(onde, ilerleme(yol, m.position()));
		}
		if (onde >= 0) return onde;
		for (VadiYapisi y : Yapilar.hepsi()) {
			if (y instanceof Kule k && k.isAlive() && koridor.equals(k.koridor) && k.getTeam() != null && takim.equals(k.getTeam().getName())) {
				onde = Math.max(onde, ilerleme(yol, k.position()));
			}
		}
		return Math.max(onde, 15);
	}

	// --- Yürüme (her tick) ---------------------------------------------------------------------------------

	/** Her tick: hedef noktaya (gerekirse yol bulucunun yolundan) WASD girdisi; duvara takılınca zıpla. */
	void hareket() {
		bot.setJumping(false);
		Vec3 konum = bot.position();
		Vec3 hedefNokta = kendiNexusunDisinda(z.hedefNokta, konum);
		if (hedefNokta == null || BotAlgi.yatay(konum, hedefNokta) <= z.durma || KitleKontrol.kokluMu(bot)) {
			bot.xxa = 0;
			bot.zza = 0;
			takilma = 0;
			sonKonum = null;
			oncekiTick = null;
			if (z.bakis != null && z.bakis.isAlive()) z.bak(z.bakis, false);
			return;
		}
		Vec3 ara = hedefNokta;
		double uzak = BotAlgi.yatay(konum, hedefNokta);
		if (uzak > 3.5) {
			// Uzak hedef (yol bulucu ~48 blok bakar) ya da yakında takıldı: yol ağındaki rotanın yakın ara noktası
			Vec3 ag = uzak > 28 || z.sayac < agZorla ? agNoktasi(konum) : null;
			YolAgi yolAgi = ag != null ? YolAgi.get(bot.level()) : null;
			if (ag != null && yolAgi != null && yolAgi.duz(konum.x, konum.z, ag.x, ag.z)) ara = ag;
			else {
				Vec3 y = yolNoktasi(konum, ag != null ? ag : hedefNokta);
				if (y != null) ara = y;
				else if (ag != null) ara = ag;
			}
		}
		sonAra = ara;
		Vec3 yon = new Vec3(ara.x - konum.x, 0, ara.z - konum.z);
		if (yon.lengthSqr() < 1.0E-6) return;
		yon = yon.normalize();
		// Yalnız gerçekten durmuşken (vanilya kaydırması işlemiyor): sürtünerek ilerlerken yön değişmesin
		boolean durdu = oncekiTick != null && BotAlgi.yatay(konum, oncekiTick) < 0.03;
		oncekiTick = konum;
		if (bot.horizontalCollision && durdu) yon = kenardanKay(yon, hedefNokta.subtract(konum));
		if (z.bakis != null && z.bakis.isAlive()) z.bak(z.bakis, false);
		else {
			bot.setYRot(BotZeka.aciYaw(yon));
			bot.setYHeadRot(bot.getYRot());
			bot.setXRot(0);
		}
		// Dünya yönünü bakışa göre WASD'ye çevir (LivingEntity.moveRelative'in tersi)
		double r = Math.toRadians(bot.getYRot()), sin = Math.sin(r), cos = Math.cos(r);
		bot.zza = (float) ((-yon.x * sin + yon.z * cos) * 0.98);
		bot.xxa = (float) ((yon.x * cos + yon.z * sin) * 0.98);
		if (bot.horizontalCollision && bot.onGround()) bot.setJumping(true);
		takilmaKontrol(konum);
	}

	/**
	 * Yürüme hedefi kendi nexusunun yapısının (gövde + hazır haritada bariyer halkası, {@link NexusEngeli}) içindeyse halkanın
	 * hemen dışına taşınır. Koridorlar kendi nexusunun ortasından başlar: maç başında koridorun ilk blokları ({@link #nokta}),
	 * nişancının hemen arkasındaki destek yeri ya da nexusu savunma noktası yapının ortasına düşüyor, bot bariyere yürüyüp
	 * zıplıyor, takılma kurtarması onu yapının üstüne / camın içine ışınlıyordu (kullanıcı, 20 Kasım 2026: Koca Yürek botu).
	 * Rakip nexus taşınmaz: ona saldırırken halkanın dibine yürünür ({@link BotSavas#saldir}).
	 */
	Vec3 kendiNexusunDisinda(Vec3 hedef, Vec3 konum) {
		if (hedef == null) return null;
		Nexus n = Mac.nexus(Takimlar.takimi(bot));
		if (n == null || !n.isAlive() || n.level() != bot.level()) return hedef;
		double r = nexusPayi(n);
		double dx = hedef.x - n.getX(), dz = hedef.z - n.getZ(), d = Math.hypot(dx, dz);
		if (d >= r) return hedef;
		if (d < 1) { // tam ortası: bota bakan kenar
			dx = konum.x - n.getX();
			dz = konum.z - n.getZ();
			d = Math.max(1.0E-3, Math.hypot(dx, dz));
		}
		return zeminde(n.getX() + dx / d * r, n.getZ() + dz / d * r);
	}

	/** Nexusun çevresinde yürüme hedefi olmayacak yarıçap: gövdenin ve bariyer halkasının dışı. */
	static double nexusPayi(Nexus n) {
		return Math.max(n.getBbWidth() / 2, NexusEngeli.DUVAR_YARICAP) + 1;
	}

	/** Herhangi bir nexusun yapısının içinde / üstünde mi (takılma ışınlaması oraya inmesin)? */
	private boolean nexusYapisinda(double x, double zz) {
		for (String t : new String[] {Takimlar.MAVI, Takimlar.KIRMIZI}) {
			Nexus n = Mac.nexus(t);
			if (n != null && n.isAlive() && n.level() == bot.level() && Math.hypot(x - n.getX(), zz - n.getZ()) < nexusPayi(n)) return true;
		}
		return false;
	}

	private void takilmaKontrol(Vec3 konum) {
		if (z.sayac % 20 != 0) return;
		if (sonKonum != null && BotAlgi.yatay(sonKonum, konum) < 0.6) {
			takilma++;
			yolTazele = 0; // yolu yeniden bul
			if (takilma >= 2) bot.setJumping(true);
			if (takilma == 2) {
				// Yol bulucu çözemiyor: 10 sn yol ağıyla (kısa hedefte de) git
				agZorla = z.sayac + 200;
				agRota = null;
			}
			if (takilma == 4 && agAra != null) {
				// Ağın ara noktası da yürünemiyor (ağın görmediği engel): o düğümü kapat, başka rota
				YolAgi ag = YolAgi.get(bot.level());
				if (ag != null) ag.engelle(agAra);
				dugumKapatma++;
				sonDugumKapatma = olayYazisi(konum) + " düğüm=" + (int) Math.floor(agAra.x) + "," + (int) Math.floor(agAra.z);
				agRota = null;
			}
			if (takilma >= 6) {
				// Uzun süre takıldı: koridordaki hedefe doğru 3 blok ötedeki güvenli yere al (nadir; harita köşeleri). Nexus
				// yapısına (bariyer halkası, cam, tepesi) asla: orada güvenli Y yapının üstü olur
				Vec3 y = kendiNexusunDisinda(z.hedefNokta, konum).subtract(konum);
				y = new Vec3(y.x, 0, y.z).normalize().scale(3);
				ServerLevel level = bot.level();
				double nx = konum.x + y.x, nz = konum.z + y.z;
				if (!nexusYapisinda(nx, nz)) {
					kurtarma++;
					sonKurtarma = olayYazisi(konum) + (agAra != null ? " ağ ara=" + (int) Math.floor(agAra.x) + "," + (int) Math.floor(agAra.z) : "");
					bot.teleportTo(nx, VadiNoktalari.guvenliY(level, nx, konum.y, nz), nz);
				} else {
					agZorla = z.sayac + 200; // ışınlanma yok: yol ağıyla dolaş
					agRota = null;
				}
				takilma = 0;
			}
		} else {
			takilma = 0;
		}
		sonKonum = konum;
	}

	/**
	 * Duvar kenarından kayma: gidiş yönü bir duvar köşesine sürtüyorsa (gövde 0,6 blok; yol ağı ve ara nokta yalnız merkez
	 * çizgisine bakar) yanlamasına açık yere kay. Ölçüm (BotOlcumTest, 29.11.2026): gerçek kurtarma ışınlanmalarının hepsinde
	 * bot hızı 0 ve çarpışmalıydı; hedef neredeyse dik duvar yüzüne bakıyordu (yanal pay %2) ya da L biçimli cebin (Iron Vale
	 * nexus kulesinin köşe kaidesi) iç köşesine, vanilya kaydırması işlemedi; 6 sn sonra ışınlanma. Yalnız bot durmuşken
	 * çağrılır; önde 1 blokluk basamak varsa (zıplayınca çıkılır) yön değişmez; önce asıl hedefin olduğu yana bakar.
	 */
	private Vec3 kenardanKay(Vec3 yon, Vec3 hedefe) {
		ServerLevel level = bot.level();
		net.minecraft.world.phys.AABB kutu = bot.getBoundingBox();
		Vec3 ileri = yon.scale(0.4);
		if (level.noCollision(bot, kutu.move(ileri))) return yon; // önü açık: çarpma başka yönde
		net.minecraft.world.phys.AABB ust = kutu.move(0, 1.25, 0);
		if (level.noCollision(bot, ust) && level.noCollision(bot, ust.move(ileri))) return yon; // basamak: zıplar
		Vec3 yan = new Vec3(-yon.z, 0, yon.x);
		if (yan.x * hedefe.x + yan.z * hedefe.z < 0) yan = yan.scale(-1); // önce asıl hedefin yanına
		for (double pay : new double[] {0.3, 0.6, 0.9}) {
			for (int isaret = 1; isaret >= -1; isaret -= 2) {
				Vec3 kay = yan.scale(pay * isaret);
				net.minecraft.world.phys.AABB k = kutu.move(kay);
				if (level.noCollision(bot, k) && level.noCollision(bot, k.move(ileri))) return kay.normalize().add(yon.scale(0.3)).normalize();
			}
		}
		return yon;
	}

	/** Takılma olayının günlük satırı (testler): konum, durum, hedef, kullanılan yol. */
	private String olayYazisi(Vec3 konum) {
		Vec3 h = z.hedefNokta;
		return (int) Math.floor(konum.x) + "," + (int) Math.floor(konum.y) + "," + (int) Math.floor(konum.z) + " durum=" + z.durum
				+ (h != null ? " hedef=" + (int) Math.floor(h.x) + "," + (int) Math.floor(h.z) : "") + " zorla=" + (z.sayac < agZorla)
				+ " yol=" + (yol != null ? yol.size() + "@" + yolIndeks : "yok")
				+ String.format(java.util.Locale.ROOT, " tam=%.2f,%.2f,%.2f ara=%s çarpma=%s yerde=%s hız=%.2f,%.2f", konum.x, konum.y, konum.z,
						sonAra == null ? "-" : String.format(java.util.Locale.ROOT, "%.1f,%.1f", sonAra.x, sonAra.z), bot.horizontalCollision, bot.onGround(),
						bot.getDeltaMovement().x, bot.getDeltaMovement().z)
				+ " yakın=" + bot.level().getEntities(bot, bot.getBoundingBox().inflate(1.0)).stream()
						.map(e -> e.getType().builtInRegistryHolder().key().identifier().getPath()).toList();
	}

	/**
	 * Yol ağı rotasındaki ara nokta: rotada bulunduğum yerden en fazla 6 düğüm ve 24 blok ilerideki, düz yürünebilen en
	 * uzak düğüm (köşe kesme). Rota 2 sn'de bir ya da hedef 4 bloktan çok değişince yenilenir; ara nokta 5 tick'te bir.
	 */
	private Vec3 agNoktasi(Vec3 konum) {
		YolAgi ag = YolAgi.get(bot.level());
		if (ag == null) return null;
		Vec3 hedefNokta = z.hedefNokta;
		if (agRota == null || agHedef == null || BotAlgi.yatay(agHedef, hedefNokta) > 4 || --agTazele <= 0) {
			agRota = ag.rota(konum, hedefNokta);
			agHedef = hedefNokta;
			agTazele = agRota == null ? 100 : 40;
			agAra = null;
		}
		if (agRota == null) return null;
		if (agAra != null && z.sayac % 5 != 0 && BotAlgi.yatay(konum, agAra) > 1.5) return agAra;
		int yakin = 0;
		double yd = Double.MAX_VALUE;
		for (int i = 0; i < agRota.size(); i++) {
			double d = BotAlgi.yatay(konum, agRota.get(i));
			if (d < yd) {
				yd = d;
				yakin = i;
			}
		}
		int en = -1;
		for (int i = yakin + 1; i < agRota.size() && i <= yakin + 6; i++) {
			Vec3 p = agRota.get(i);
			if (BotAlgi.yatay(konum, p) > 24) break;
			if (ag.duz(konum.x, konum.z, p.x, p.z)) en = i;
		}
		agAra = agRota.get(en >= 0 ? en : Math.min(yakin + 1, agRota.size() - 1));
		return agAra;
	}

	private Vec3 yolNoktasi(Vec3 konum, Vec3 hedef) {
		if (yol == null || yolHedefi == null || yolHedefi.distanceToSqr(hedef) > 9 || --yolTazele <= 0) {
			yol = null;
			if (Botlar.yolButcesi-- > 0) {
				yol = yolBul(bot.level(), konum, hedef);
				yolIndeks = 0;
				yolTazele = 60;
				yolHedefi = hedef;
			}
		}
		if (yol == null) return null;
		while (yolIndeks < yol.size() && BotAlgi.yatay(konum, yol.get(yolIndeks)) < 0.9) yolIndeks++;
		// Bir sonraki düğüm daha yakınsa atla (köşe kesme)
		while (yolIndeks + 1 < yol.size() && BotAlgi.yatay(konum, yol.get(yolIndeks + 1)) < BotAlgi.yatay(yol.get(yolIndeks), yol.get(yolIndeks + 1))) yolIndeks++;
		if (yolIndeks >= yol.size()) {
			yolTazele = 0;
			return null;
		}
		return yol.get(yolIndeks);
	}

	/** Yardımcı zombiler (dünyaya eklenmez): yalnız yol bulucuları kullanılır. */
	private static final Map<ServerLevel, Zombie> REHBER = new WeakHashMap<>();

	static List<Vec3> yolBul(ServerLevel level, Vec3 bas, Vec3 hedef) {
		Zombie z = REHBER.computeIfAbsent(level, l -> {
			Zombie y = net.minecraft.world.entity.EntityTypes.ZOMBIE.create(l, EntitySpawnReason.EVENT);
			if (y == null) return null;
			y.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48);
			y.getNavigation().setRequiredPathLength(48);
			return y;
		});
		if (z == null) return null;
		z.setPos(bas.x, bas.y, bas.z);
		z.setOnGround(true);
		double y = Double.isNaN(hedef.y) ? bas.y : hedef.y;
		Path p = z.getNavigation().createPath(BlockPos.containing(hedef.x, y, hedef.z), 1);
		if (p == null || p.getNodeCount() == 0) return null;
		List<Vec3> l = new ArrayList<>(p.getNodeCount());
		for (int i = 0; i < p.getNodeCount(); i++) {
			Node n = p.getNode(i);
			l.add(new Vec3(n.x + 0.5, n.y, n.z + 0.5));
		}
		return l;
	}

	// --- Koridor geometrisi --------------------------------------------------------------------------------

	/** Şu an izlenen koridor: takım görevinin koridoru ({@link BotZeka#gorevKoridoru}), yoksa rolün koridoru. */
	String koridor() {
		return z.gorevKoridoru != null ? z.gorevKoridoru : rolKoridoru();
	}

	/** Rolün koridoru (destek nişancıyla altta, ormancı ortada sayılır). ARAM'da tek koridor var: herkes orta (Ar-Ge 26). */
	String rolKoridoru() {
		if (MacModu.aram()) return "orta";
		return switch (z.rol) {
			case "ust" -> "ust";
			case "alt", "destek" -> "alt";
			default -> "orta";
		};
	}

	private List<Vec3> onbellekYol;
	private String onbellekAnahtar;

	/** Kendi nexusundan rakibe koridor yol noktaları (y = NaN). */
	List<Vec3> koridorYolu() {
		String takim = Takimlar.takimi(bot);
		String anahtar = takim + "/" + koridor();
		if (!anahtar.equals(onbellekAnahtar) || onbellekYol == null) {
			List<Vec3> l = new ArrayList<>(VadiNoktalari.get(bot.level().getServer()).koridor(koridor()));
			if (Takimlar.KIRMIZI.equals(takim)) Collections.reverse(l);
			onbellekYol = l;
			onbellekAnahtar = anahtar;
		}
		return onbellekYol;
	}

	/** Bota en yakın koridorun (kendi nexusundan) yol noktaları: ormancı kaçarken ve üsse dönerken bunu izler. */
	List<Vec3> enYakinKoridor() {
		VadiNoktalari n = VadiNoktalari.get(bot.level().getServer());
		List<Vec3> en = koridorYolu();
		double enD = Double.MAX_VALUE;
		for (String k : new String[] {"ust", "orta", "alt"}) {
			List<Vec3> l = new ArrayList<>(n.koridor(k));
			if (l.size() < 2) continue;
			if (Takimlar.KIRMIZI.equals(Takimlar.takimi(bot))) Collections.reverse(l);
			Vec3 p = nokta(l, ilerleme(l, bot.position()));
			double d = BotAlgi.yatay(p, bot.position());
			if (d < enD) {
				enD = d;
				en = l;
			}
		}
		return en;
	}

	/** Noktanın koridor boyunca ilerlemesi (blok; en yakın parçaya izdüşüm). */
	static double ilerleme(List<Vec3> yol, Vec3 p) {
		double enIyi = Double.MAX_VALUE, sonuc = 0, toplam = 0;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double dx = b.x - a.x, dz = b.z - a.z, uz = Math.sqrt(dx * dx + dz * dz);
			if (uz < 1.0E-6) continue;
			double t = ((p.x - a.x) * dx + (p.z - a.z) * dz) / (uz * uz);
			t = Math.max(0, Math.min(1, t));
			double qx = a.x + dx * t, qz = a.z + dz * t;
			double d = (p.x - qx) * (p.x - qx) + (p.z - qz) * (p.z - qz);
			if (d < enIyi) {
				enIyi = d;
				sonuc = toplam + uz * t;
			}
			toplam += uz;
		}
		return sonuc;
	}

	/** Koridor boyunca {@code s} blok ilerideki nokta (y = arazi). */
	Vec3 nokta(List<Vec3> yol, double s) {
		double toplam = 0;
		for (int i = 0; i + 1 < yol.size(); i++) {
			Vec3 a = yol.get(i), b = yol.get(i + 1);
			double uz = Math.sqrt((b.x - a.x) * (b.x - a.x) + (b.z - a.z) * (b.z - a.z));
			if (toplam + uz >= s) {
				double t = uz < 1.0E-6 ? 0 : (s - toplam) / uz;
				return zeminde(a.x + (b.x - a.x) * t, a.z + (b.z - a.z) * t);
			}
			toplam += uz;
		}
		Vec3 son = yol.getLast();
		return zeminde(son.x, son.z);
	}

	private Vec3 zeminde(double x, double z) {
		ServerLevel level = bot.level();
		int y = VadiNoktalari.yukseklik(level, net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
		return new Vec3(x, y, z);
	}

	private Vec3 usKonumu() {
		VadiNoktalari.Us us = VadiNoktalari.get(bot.level().getServer()).us(Takimlar.takimi(bot));
		return new Vec3(us.x, us.y, us.z);
	}
	static { MacDurumu.sunucuDurunca("BotHareket.REHBER", REHBER::clear); } // sıfırlama defteri
}
