package com.kuzencraft.sampiyonlar.champion.champions;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.Destek;
import com.kuzencraft.sampiyonlar.champion.GorselEfekt;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KaliciYuk;
import com.kuzencraft.sampiyonlar.champion.Katilim;
import com.kuzencraft.sampiyonlar.champion.KayitSirasi;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.ModelAnimasyon;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.PlayerState;
import com.kuzencraft.sampiyonlar.champion.StilAraligi;
import com.kuzencraft.sampiyonlar.champion.Yapi;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.LolVeri;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Doymaz Canavar (Doymaz Canavar esinli): arduvaz derili, kemik dikenli, dört kehribar gözlü, ağzı göğsüne kadar açılan bir mağara canavarı.
 * <ul>
 *   <li>Pasif – Etobur: bir düşmanı öldürünce can ve mana kazanır.</li>
 *   <li>1 – Yarılma: baktığı yerde gecikmeyle yer yarılır; içindekiler havaya kalkar, sonra yavaşlar.</li>
 *   <li>2 – Vahşi Çığlık: önündeki koniye çığlık atar; hasar ve susturma.</li>
 *   <li>3 – Keskin Dikenler: sonraki 3 vuruşu önündeki çizgiye diken saçar (azami cana göre hasar, azalan yavaşlatma).</li>
 *   <li>4 – Ziyafet: yakındaki düşmanı yer (gerçek hasar). Öldürürse kalıcı olarak büyür: can, boy, menzil
 *       (maç boyu; ölünce kaybolmaz, maç başında sıfırlanır — ortak {@link KaliciYuk}).</li>
 * </ul>
 * Sayılar LoL verisinden ({@code lol_degerleri.json → doymaz_canavar}).
 */
@KayitSirasi(43)
@StilAraligi(5700)
public class DoymazCanavar extends Champion {
	// Görsel stiller (5700-5799; çizimleri istemcide client/efekt/stil/DoymazCanavarEfektleri)
	public static final int STIL_DC_YARIK_UYARI = 5701; // Yarılma uyarısı: yerde mor çatlak dairesi (yer)
	public static final int STIL_DC_YARIK = 5702;       // Yarılma: yerden fışkıran mor kemik dikenler (patlama, boyut = yarıçap)
	public static final int STIL_DC_CIGLIK = 5703;      // Vahşi Çığlık: genişleyen mor ses konisi (ışın; genişlik = koni sonu)
	public static final int STIL_DC_DIKEN_HAZIR = 5704; // Keskin Dikenler hazır: sırtta parlayan diken sırası (varlık; boyut = kalan vuruş)
	public static final int STIL_DC_DIKEN = 5705;       // Keskin Dikenler: yerden çizgi boyunca fışkıran dikenler (ışın)
	public static final int STIL_DC_ISIRIK = 5706;      // Ziyafet: kapanan dev çene (iki hilal) (patlama)
	public static final int STIL_DC_BUYUME = 5707;      // Ziyafet yığını: ayakta mor büyüme halkası (patlama)

	private static final int YARILMA = 0, CIGLIK = 1, DIKEN = 2, ZIYAFET = 3;
	private static final String ON = "doymaz_canavar.";
	static final String YIGIN = ON + "yigin", CAN = ON + "can", BOYUT = ON + "boyut", MENZIL = ON + "menzil", BIRIM = ON + "birim";
	private static final Identifier BOY = Sampiyonlar.id("doymaz_canavar_boy");

	public DoymazCanavar() {
		super("doymaz_canavar", "Doymaz Canavar");
	}

	record Yarik(Vec3 merkez, double r, int[] kalan) {}

	static final class Veri {
		final List<Yarik> yariklar = new ArrayList<>();
		int wKalan = -1;
		Vec3 wYon;
		int eVurus, eKalan, eGorsel;
		/** Düz vuruş sayacı (3B model: her ikinci vuruş ısırık klibi). */
		int vurusSayisi;
	}

	@Override
	public Object yeniVeri() {
		return new Veri();
	}

	@Override
	public String[] yetenekAdlari() {
		return new String[] {"Çatlayan Toprak", "Açlık Uluması", "Diken Yaylımı", "Tek Lokma"};
	}

	@Override
	public String rol() {
		return "Tank · Büyücü";
	}

	@Override
	public String[] pasif() {
		return new String[] {"Dipsiz Mide", "Bir düşmanı öldürünce 18-52 can ve 4,7-9,5 mana kazanırsın (seviyeyle artar)."};
	}

	@Override
	public String[] yetenekAciklamalari() {
		return new String[] {
				"Baktığın yer 0,6 sn sonra yarılır: içindekiler 80-300 (+%100 YG) büyü alır, 1 sn havaya kalkar, sonra 1,5 sn %60 "
						+ "yavaşlar. (6 sn)",
				"Yarım saniye sonra önündeki 60 derecelik koniye çığlık atarsın: 80-280 (+%70 YG) büyü ve 1,6-2 sn susturma. (11-9 sn)",
				"6 sn içindeki sonraki 3 vuruşun önündeki çizgiye diken saçar: 30-110 (+%30 YG) + hedefin azami canının %2,5-3,9'u "
						+ "(+Tek Lokma yığını başına %0,5) büyü ve 1,5 sn'de azalan %30-50 yavaşlatma. (8-4 sn)",
				"Yanındaki düşmanı yersin: şampiyona 300-650 (+%50 YG, +bonus canının %10'u), diğerlerine 1200 gerçek hasar. Öldürürsen "
						+ "kalıcı yığın: +80-160 can, büyürsün, menzilin uzar (minyon/canavardan en çok 6). (80-60 sn)",
		};
	}

	@Override
	public Nisan nisan(int slot, int[] aktifSureler) {
		return switch (slot) {
			case YARILMA -> Nisan.alan(lolBlok(YARILMA, "menzil"), lolBlok(YARILMA, "yaricap"));
			case CIGLIK -> Nisan.cizgi(lolBlok(CIGLIK, "menzil"), lolBlok(CIGLIK, "menzil") * Math.tan(Math.toRadians(30)) * 2);
			case ZIYAFET -> Nisan.hedef(lolBlok(ZIYAFET, "menzil") + 1.0);
			default -> Nisan.YOK;
		};
	}

	@Override
	public int temelBekleme(int slot) {
		return switch (slot) {
			case YARILMA -> 6 * 20;
			case CIGLIK -> 11 * 20;
			case DIKEN -> 8 * 20;
			case ZIYAFET -> 80 * 20;
			default -> 0;
		};
	}

	@Override
	public boolean kullan(ServerPlayer oyuncu, PlayerState durum, int slot, Vec3 yon) {
		Veri v = durum.veri();
		return switch (slot) {
			case YARILMA -> yarilma(oyuncu, durum, v);
			case CIGLIK -> ciglik(oyuncu, durum, v);
			case DIKEN -> diken(oyuncu, durum, v);
			case ZIYAFET -> ziyafet(oyuncu, durum);
			default -> false;
		};
	}

	/** Ziyafet yığını (maç boyu kalıcı). */
	public static int yigin(ServerPlayer p) {
		return (int) KaliciYuk.al(p, YIGIN);
	}

	// --- Pasif: Etobur -------------------------------------------------------------------------------------------------------

	@Override
	public void oldu(LivingEntity olen, DamageSource kaynak) {
		if (!(kaynak.getEntity() instanceof ServerPlayer p) || olen == p) return;
		PlayerState d = AbilityManager.durumVarsa(p, this);
		if (d == null || d.statlar == null || !p.isAlive() || p.isSpectator() || p.isAlliedTo(olen)) return; // maçta ölü = izleyici
		var ps = d.statlar.veri.pasif;
		int sv = d.statlar.seviye;
		Destek.iyilestir(p, (float) LolVeri.seviyeArasi(ps.d("iyilesme", 1), ps.d("iyilesme", 2), sv));
		d.statlar.mana = Math.min(d.statlar.maxMana(), d.statlar.mana + LolVeri.seviyeArasi(ps.d("mana", 1), ps.d("mana", 2), sv));
		p.level().sendParticles(ParticleTypes.SOUL, olen.getX(), olen.getY(0.5), olen.getZ(), 5, 0.2, 0.3, 0.2, 0.03);
	}

	// --- 1: Yarılma ----------------------------------------------------------------------------------------------------------

	private boolean yarilma(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		Vec3 m = Hedefleme.yereNisan(oyuncu, durum.blok(YARILMA, "menzil"));
		if (m == null) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.yere_nisan", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, YARILMA)));
			return false;
		}
		double r = durum.blok(YARILMA, "yaricap");
		int gecikme = Math.max(1, durum.tick(YARILMA, "gecikme"));
		v.yariklar.add(new Yarik(m, r, new int[] {gecikme}));
		GorselEfekt.yer(oyuncu.level(), STIL_DC_YARIK_UYARI, m, r, gecikme);
		oyuncu.level().playSound(null, m.x, m.y, m.z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.PLAYERS, 0.5F, 0.6F);
		return true;
	}

	private void yarikTick(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		Iterator<Yarik> it = v.yariklar.iterator();
		while (it.hasNext()) {
			Yarik y = it.next();
			if (--y.kalan()[0] > 0) continue;
			it.remove();
			double hasar = durum.d(YARILMA, "hasar") + durum.ap() * durum.d(YARILMA, "apOrani");
			int havada = durum.tick(YARILMA, "havada");
			// 0,5 blok: hedefin kenarı alana girsin (LoL alanı birimin kenarına göre)
			for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, y.merkez(), y.r() + 0.5, 2.5)) {
				AbilityManager.ekHasar(oyuncu, h, hasar, Hasar.Tur.BUYU);
				if (!h.isAlive()) continue;
				KitleKontrol.havayaKaldir(h, havada, 1.2);
				// Havada kalış bitince 1,5 sn yavaşlama (yavaşlatma havadayken de sürer, etkisi inişte görülür)
				KitleKontrol.yavaslat(h, havada + durum.tick(YARILMA, "yavasSure"), durum.d(YARILMA, "yavas"));
			}
			GorselEfekt.patlama(level, STIL_DC_YARIK, y.merkez(), y.r() + 0.5, 14);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, y.merkez().x, y.merkez().y + 0.4, y.merkez().z, 20, y.r() * 0.5, 0.4, y.r() * 0.5, 0.08);
			level.playSound(null, y.merkez().x, y.merkez().y, y.merkez().z, SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 1.3F, 0.5F);
			level.playSound(null, y.merkez().x, y.merkez().y, y.merkez().z, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 1.3F, 0.6F);
		}
	}

	// --- 2: Vahşi Çığlık -----------------------------------------------------------------------------------------------------

	private boolean ciglik(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		if (v.wKalan >= 0) return false;
		v.wKalan = Math.max(1, durum.tick(CIGLIK, "gecikme"));
		v.wYon = Hedefleme.duzBakis(oyuncu);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.PLAYERS, 0.8F, 0.6F);
		return true;
	}

	/** Koni içindeki düşmanlar (yatay açı, LoL: 60 derece, 650 menzil). */
	static List<LivingEntity> konidekiler(ServerPlayer oyuncu, Vec3 yon, double menzil, double aciDerece) {
		List<LivingEntity> l = new ArrayList<>();
		double yari = Math.toRadians(aciDerece / 2);
		Vec3 o = oyuncu.position();
		for (LivingEntity h : KitleKontrol.alandakiDusmanlar(oyuncu, o, menzil + 0.5, 3)) {
			Vec3 f = new Vec3(h.getX() - o.x, 0, h.getZ() - o.z);
			double uz = f.length();
			if (uz < 0.8) { // gövdeye değen hedef açıdan bağımsız
				l.add(h);
				continue;
			}
			double aci = Math.acos(Math.max(-1, Math.min(1, f.scale(1 / uz).dot(yon))));
			// Kenar payı: hedefin yarı genişliği (LoL alanları birimin kenarına göre)
			if (aci <= yari + Math.atan2(h.getBbWidth() / 2, uz)) l.add(h);
		}
		return l;
	}

	private void ciglikPatla(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		ServerLevel level = oyuncu.level();
		double menzil = durum.blok(CIGLIK, "menzil");
		double aci = durum.d(CIGLIK, "aci");
		double hasar = durum.d(CIGLIK, "hasar") + durum.ap() * durum.d(CIGLIK, "apOrani");
		for (LivingEntity h : konidekiler(oyuncu, v.wYon, menzil, aci)) {
			AbilityManager.ekHasar(oyuncu, h, hasar, Hasar.Tur.BUYU);
			if (h.isAlive()) KitleKontrol.sustur(h, durum.tick(CIGLIK, "susturma"));
		}
		Vec3 bas = oyuncu.position().add(0, 1.2, 0);
		GorselEfekt.isin(level, STIL_DC_CIGLIK, bas.add(v.wYon.scale(0.8)), bas.add(v.wYon.scale(menzil)),
				menzil * Math.tan(Math.toRadians(aci / 2)) * 2, 12);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.4F, 0.7F);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.5F, 1.4F);
	}

	// --- 3: Keskin Dikenler --------------------------------------------------------------------------------------------------

	private boolean diken(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		v.eVurus = (int) durum.d(DIKEN, "vurus");
		v.eKalan = durum.tick(DIKEN, "sure");
		if (v.eGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
		v.eGorsel = GorselEfekt.varlik(oyuncu.level(), STIL_DC_DIKEN_HAZIR, oyuncu, v.eVurus, v.eKalan);
		oyuncu.level().playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0F, 0.6F);
		return true;
	}

	/** Diken çizgisinin genişliği (LoL 340-500, bonus boyuta göre). */
	static double dikenGenislik(PlayerState durum, double boyut) {
		double oran = Math.min(1, boyut / Math.max(0.01, durum.d(ZIYAFET, "boyutEnCok")));
		return LolVeri.blok(durum.d(DIKEN, "genislik") + (durum.d(DIKEN, "genislikEnCok") - durum.d(DIKEN, "genislik")) * oran);
	}

	/**
	 * 3B model: düz vuruşun klibi pençe (OtomatikSaldiri yayınlar); her ikinci vuruş ısırık (özel 0), Keskin Dikenler
	 * doluyken diken savurma (özel 1). Aynı tick'te gelen ikinci bildirim istemcide pençenin yerine geçer; süre düz vuruş
	 * klibininkiyle aynı (saldırı aralığı × {@code animasyon.json} oranı, sınırlı).
	 */
	private static void vurusKlibi(ServerPlayer oyuncu, PlayerState durum, Veri v) {
		boolean dikenli = v.eVurus > 0 && v.eKalan > 0;
		if (!dikenli && (++v.vurusSayisi & 1) == 1) return;
		if (durum.statlar == null) return;
		com.google.gson.JsonObject a = LolVeri.animasyon();
		double sn = Math.max(4, Math.round(20 / durum.statlar.saldiriHizi())) / 20.0 * a.get("mcDuzVurusOrani").getAsDouble();
		sn = Math.max(a.get("mcDuzVurusEnKisa").getAsDouble(), Math.min(a.get("mcDuzVurusEnUzun").getAsDouble(), sn));
		ModelAnimasyon.yayinla(oyuncu, ModelAnimasyon.OZEL + (dikenli ? 1 : 0), (int) Math.round(sn * 20));
	}

	@Override
	public void saldiriIsabet(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef, double hasar, boolean kritik) {
		Veri v = durum.veri();
		vurusKlibi(oyuncu, durum, v);
		if (v.eVurus <= 0 || v.eKalan <= 0) return;
		v.eVurus--;
		ServerLevel level = oyuncu.level();
		Vec3 yon = new Vec3(hedef.getX() - oyuncu.getX(), 0, hedef.getZ() - oyuncu.getZ());
		yon = yon.lengthSqr() < 1.0E-4 ? Hedefleme.duzBakis(oyuncu) : yon.normalize();
		Vec3 bas = oyuncu.position().add(0, 0.5, 0);
		double uzunluk = durum.blok(DIKEN, "menzil");
		double genislik = dikenGenislik(durum, KaliciYuk.al(oyuncu, BOYUT));
		int yig = yigin(oyuncu);
		for (LivingEntity h : Hedefleme.cizgidekiDusmanlar(oyuncu, bas, yon, uzunluk, genislik)) {
			double miktar;
			if (com.kuzencraft.sampiyonlar.mac.OrmanYavrusu.canavarMi(h)) {
				miktar = durum.d(DIKEN, "canavarHasar") + durum.ap() * durum.d(DIKEN, "apOrani");
			} else {
				double oran = durum.d(DIKEN, "canOrani") + yig * durum.d(DIKEN, "yigCanOrani");
				miktar = durum.d(DIKEN, "hasar") + durum.ap() * durum.d(DIKEN, "apOrani") + oran * Hasar.lolCan(h);
			}
			AbilityManager.ekHasar(oyuncu, h, miktar, Hasar.Tur.BUYU);
			if (h.isAlive()) KitleKontrol.yavaslatAzalan(h, durum.tick(DIKEN, "yavasSure"), durum.d(DIKEN, "yavas"));
		}
		GorselEfekt.isin(level, STIL_DC_DIKEN, bas.add(yon.scale(0.6)).add(0, -0.45, 0), bas.add(yon.scale(uzunluk)).add(0, -0.45, 0), genislik, 12);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.POINTED_DRIPSTONE_LAND, SoundSource.PLAYERS, 1.2F, 0.6F);
		if (v.eVurus <= 0) {
			v.eKalan = 0;
			if (v.eGorsel > 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
			v.eGorsel = 0;
		} else {
			if (v.eGorsel > 0) GorselEfekt.bitir(level, v.eGorsel, oyuncu.position());
			v.eGorsel = GorselEfekt.varlik(level, STIL_DC_DIKEN_HAZIR, oyuncu, v.eVurus, v.eKalan);
		}
	}

	@Override
	public double ekSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum, LivingEntity hedef) {
		return surekliEkSaldiriMenzili(oyuncu, durum);
	}

	@Override
	public double azamiEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		return surekliEkSaldiriMenzili(oyuncu, durum);
	}

	/** Ziyafet yığınlarından kalıcı menzil + Keskin Dikenler hazırken +50. */
	@Override
	public double surekliEkSaldiriMenzili(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		double ek = KaliciYuk.al(oyuncu, MENZIL);
		if (v.eVurus > 0 && v.eKalan > 0) ek += durum.d(DIKEN, "ekMenzil");
		return LolVeri.blok(ek);
	}

	// --- 4: Ziyafet ----------------------------------------------------------------------------------------------------------

	/** Ziyafet menzili (blok): 175 + yığın başına 2,5 (en çok +25); +1 blok MC payı (yakın dövüş hedefin kenarına). */
	static double ziyafetMenzili(ServerPlayer oyuncu, PlayerState durum) {
		double ek = Math.min(durum.d(ZIYAFET, "yigMenzilEnCok"), yigin(oyuncu) * durum.d(ZIYAFET, "yigMenzil"));
		return LolVeri.blok(durum.d(ZIYAFET, "menzil") + ek) + 1.0;
	}

	private boolean ziyafet(ServerPlayer oyuncu, PlayerState durum) {
		LivingEntity h = Hedefleme.nisanAlinan(oyuncu, ziyafetMenzili(oyuncu, durum));
		if (h == null || h instanceof Yapi) {
			oyuncu.sendOverlayMessage(Component.translatable("sampiyonlar.mesaj.nisangahta_dusman_yok", com.kuzencraft.sampiyonlar.Ceviri.yetenekAdi(this, ZIYAFET)));
			return false;
		}
		ServerLevel level = oyuncu.level();
		boolean sampiyon = Katilim.sampiyonMu(h);
		double bonusCan = durum.statlar == null ? 0 : durum.statlar.bonusCan();
		double miktar = (sampiyon ? durum.d(ZIYAFET, "hasar") : durum.d(ZIYAFET, "birimHasar"))
				+ durum.ap() * durum.d(ZIYAFET, "apOrani") + bonusCan * durum.d(ZIYAFET, "bonusCanOrani");
		AbilityManager.ekHasar(oyuncu, h, miktar, Hasar.Tur.GERCEK);
		GorselEfekt.patlama(level, STIL_DC_ISIRIK, h.position().add(0, h.getBbHeight() * 0.5, 0), Math.max(1.6, h.getBbHeight() * 1.1), 12);
		level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 1.6F, 0.5F);
		level.playSound(null, h.getX(), h.getY(), h.getZ(), SoundEvents.RAVAGER_ATTACK, SoundSource.PLAYERS, 1.2F, 0.7F);
		if (!h.isAlive()) yiginKazan(oyuncu, durum, h);
		return true;
	}

	/** Ziyafet öldürdü: yığın (minyon/epik olmayan canavardan en çok 6). */
	private void yiginKazan(ServerPlayer oyuncu, PlayerState durum, LivingEntity olen) {
		boolean sinirli = !Katilim.sampiyonMu(olen) && !KaliciYuk.epik(olen);
		if (sinirli) {
			if (KaliciYuk.al(oyuncu, BIRIM) >= durum.d(ZIYAFET, "birimYigEnCok")) return;
			KaliciYuk.ekle(oyuncu, BIRIM, 1);
		}
		KaliciYuk.ekle(oyuncu, YIGIN, 1);
		KaliciYuk.ekle(oyuncu, CAN, durum.d(ZIYAFET, "yigCan"));
		KaliciYuk.ayarla(oyuncu, BOYUT, Math.min(durum.d(ZIYAFET, "boyutEnCok"), KaliciYuk.al(oyuncu, BOYUT) + durum.d(ZIYAFET, "yigBoyut")));
		KaliciYuk.ayarla(oyuncu, MENZIL, Math.min(durum.d(ZIYAFET, "saldiriMenziliEnCok"), KaliciYuk.al(oyuncu, MENZIL) + durum.d(ZIYAFET, "yigSaldiriMenzili")));
		ServerLevel level = oyuncu.level();
		GorselEfekt.patlama(level, STIL_DC_BUYUME, oyuncu.position().add(0, 0.1, 0), 1.8, 14);
		level.playSound(null, oyuncu.getX(), oyuncu.getY(), oyuncu.getZ(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.5F, 0.5F);
	}

	// --- tick, HUD, temizlik ------------------------------------------------------------------------------------------------

	@Override
	public void tick(ServerPlayer oyuncu, PlayerState durum) {
		Veri v = durum.veri();
		if (!v.yariklar.isEmpty()) yarikTick(oyuncu, durum, v);
		if (v.wKalan >= 0 && --v.wKalan < 0) ciglikPatla(oyuncu, durum, v);
		if (v.eKalan > 0 && --v.eKalan == 0) {
			v.eVurus = 0;
			if (v.eGorsel > 0) GorselEfekt.bitir(oyuncu.level(), v.eGorsel, oyuncu.position());
			v.eGorsel = 0;
		}
		// Kalıcı yığınlar: bonus can (stat) ve boy (öznitelik)
		if (durum.statlar != null) durum.statlar.kaliciAyarla("can", "doymaz_canavar_r", KaliciYuk.al(oyuncu, CAN));
		boyAyarla(oyuncu, KaliciYuk.al(oyuncu, BOYUT));
	}

	private static void boyAyarla(ServerPlayer p, double boyut) {
		AttributeInstance inst = p.getAttribute(Attributes.SCALE);
		if (inst == null) return;
		AttributeModifier eski = inst.getModifier(BOY);
		if (boyut <= 0) {
			if (eski != null) inst.removeModifier(BOY);
			return;
		}
		if (eski != null && Math.abs(eski.amount() - boyut) < 1.0E-4) return;
		inst.addOrUpdateTransientModifier(new AttributeModifier(BOY, boyut, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
	}

	@Override
	public void birakildi(ServerPlayer oyuncu) {
		boyAyarla(oyuncu, 0);
	}

	@Override
	public void macTemizligi(List<ServerPlayer> oyuncular) {
		for (ServerPlayer p : oyuncular) boyAyarla(p, 0); // yığınları KaliciYuk siler; boy bir sonraki tick'te 0'dan kurulur
	}

	@Override
	public int hudYuk(ServerPlayer oyuncu, PlayerState durum) {
		return yigin(oyuncu);
	}

	@Override
	public String hudYukEtiketi(int yuk) {
		return com.kuzencraft.sampiyonlar.Ceviri.istemcide("sampiyonlar.yuk.doymaz_canavar", yuk);
	}

	@Override
	public int[] hudAktifSureler(PlayerState durum) {
		Veri v = durum.veri();
		return new int[] {0, Math.max(0, v.wKalan), v.eVurus > 0 ? v.eKalan : 0, 0};
	}
}
