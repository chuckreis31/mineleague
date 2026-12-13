package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.champion.Champion;
import com.kuzencraft.sampiyonlar.champion.ChampionRegistry;
import com.kuzencraft.sampiyonlar.champion.Hedefleme;
import com.kuzencraft.sampiyonlar.champion.KitleKontrol;
import com.kuzencraft.sampiyonlar.champion.Kukla;
import com.kuzencraft.sampiyonlar.champion.Nisan;
import com.kuzencraft.sampiyonlar.champion.SihirdarBuyuleri;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.champion.Yoldas;
import com.kuzencraft.sampiyonlar.client.GorunumAyari;
import com.kuzencraft.sampiyonlar.client.SampiyonlarClient;
import com.kuzencraft.sampiyonlar.client.efekt.CubukNisani;
import com.kuzencraft.sampiyonlar.client.efekt.KatmanAnahtari;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Epikler;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyon;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.Nexus;
import com.kuzencraft.sampiyonlar.mac.Sis;
import com.kuzencraft.sampiyonlar.mac.VadiYapisi;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleri;
import com.kuzencraft.sampiyonlar.stat.EsyaPasifleriTank;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Can çubuğuna bakarak nişan: {@link CubukNisanTest} / {@link UzakNisanTest}'te ayrı ölçümü olmayan yollar (Ar-Ge 27 tur 6;
 * maçta, ben Kaşif). Her ölçümün karşı ölçümü var: çubuk hedefi yokken aynı işlem etkisiz (ya da başka yere gider).
 * <ol>
 *   <li>Normal vuruş: inhibitör, Baron, ejderha ve rakibin çağrılan birimi (Tibbers) çubuğundan vurulur. Karşı ölçüm:
 *       aynı açıda çubuklar çizilmiyorken vuruş yok (ejderha, Tibbers). İnhibitör ve Baron'da karşı ölçüm yalnız seçimde:
 *       çubuk birimin üstüne bindiği için tık çubuk olmadan da ona gider (o da ölçülür).</li>
 *   <li>Çarp: ejderha çubuğundan epik canavara gider. Karşı ölçüm: çubuk hedefi yokken epik hasar almaz.</li>
 *   <li>Nexus (kule / inhibitörle aynı yol): çubuğu çizilir, canı düşünce dolgu kısalır, takım görmese de çizilir (yapılar
 *       sisten etkilenmez; aynı yerdeki rakip şampiyon sistedir) ve çubuğundan normal vuruş gider.</li>
 *   <li>Arındırıcı Lütuf ve Şövalye Andı: gerçek eşya tuşu yoluyla ({@code DukkanPayload} KULLAN) dostun çubuğundan; etki
 *       dostta ölçülür (arınma + iyileşme; hasar yönlendirme + dostun hasarından iyileşme).</li>
 *   <li>40 bloktan uzun menzilli hedefli yetenek taraması: yalnız Caitlyn R ({@link UzakNisanTest} ölçüyor).</li>
 * </ol>
 */
@Katman(Katman.ORTA)
public class CubukNisanEkTest extends GorunumOrtak {
	private static final String DOST = "GorDost";
	private int rakip, dost;
	/** Ayağımın yüksekliği (büyük birimlerde yükseltilir: {@link #yuksel}). */
	private double benY = BEN.y;
	/** {@code @p} sahte oyuncuyu seçebilir: tp komutları adla. */
	private String benAd;

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			c.runOnClient(mc -> GorunumAyari.varsayilan());
			macKur(List.of());
			benAd = gercekAd(s);
			uzunMenzilTaramasi();
			rakip = rakipKur();
			dost = s.computeOnServer(sv -> sahte(sv, DOST, Takimlar.MAVI, "kasif", new Vec3(BEN.x + 30, BEN.y, BEN.z + 30)).getId());
			kenaraCek(RAKIP);
			c.waitTicks(10);
			inhibitorCubugu();
			epikCubugu("ejder", "ejder:cehennem");
			baronCubugu();
			cagrilanBirimCubugu();
			nexusCubugu();
			arit();
			sovalyeAndi();
			kapat();
		}
		bitir("Can cubuguna bakarak nisan: inhibitor, epik, cagrilan birim, nexus, Arit, Sovalye Andi (Ar-Ge 27 tur 6)");
	}

	// --- Yardımcılar (CubukNisanTest'teki kalıp) ------------------------------------------------------------------------

	private void bakYer(double yaw, double pitch) {
		s.runCommand("tp " + benAd + " " + BEN.x + " " + benY + " " + BEN.z + " " + yaw + " " + pitch);
		c.waitTicks(3);
	}

	/** {@code yaw}'a dönüp bakışı yukarı birer derece tarar. @return nişangâh {@code id}'nin çubuğundayken en yukarıdaki açı (yoksa 99) */
	private int cubukAcisi(String ad, double yaw, int id, int bas, int son) {
		int enUst = 99;
		StringBuilder dokum = new StringBuilder();
		for (int pitch = bas; pitch >= son; pitch--) {
			bakYer(yaw, pitch);
			int hid = c.computeOnClient(mc -> CubukNisani.hedefId());
			dokum.append(pitch).append(':').append(hid == id ? "X" : hid < 0 ? "-" : "?").append(' ');
			if (hid == id) enUst = pitch;
		}
		satir(ad + " aci dokumu (X = cubukta): " + dokum);
		return enUst;
	}

	/**
	 * Büyük birimin (inhibitör, epik canavar) çubuğu yerden bakınca kendi gövdesinin görüntüsü içinde kalır: tık gövdeden
	 * gider, çubuk yolu ölçülmüş olmaz. Gözümü birimin boyunun üstüne çıkarır (ayağımın altında bariyer): çubuk gövdenin
	 * üstünde, boşlukta görünür.
	 */
	private void yuksel(int id) {
		double boy = s.computeOnServer(sv -> (double) varlik(sv, id).getBbHeight());
		benY = Math.ceil(BEN.y + boy - 1.62);
		s.runCommand("setblock " + (int) Math.floor(BEN.x) + " " + ((int) benY - 1) + " " + (int) Math.floor(BEN.z) + " barrier");
		satir("goz yuksekligi: birim boyu " + boy + ", ayagim " + (benY - BEN.y) + " blok yukarida");
		bakYer(-90, 0);
		c.waitTicks(10);
	}

	private void in() {
		if (benY == BEN.y) return;
		s.runCommand("setblock " + (int) Math.floor(BEN.x) + " " + ((int) benY - 1) + " " + (int) Math.floor(BEN.z) + " air");
		benY = BEN.y;
		bakYer(-90, 0);
	}

	/** Yerden (oyuncunun gerçek durumu): çubuğun görüldüğü açıda tıklamak birime hasar verir (çubuk ya da gövde yolundan). */
	private void yerdenVurus(String ad, double yaw, int id) {
		int aci = cubukAcisi(ad + " (yerden)", yaw, id, 0, -65);
		kontrol(ad + " yerden: nisangah cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci == 99) return;
		bakYer(yaw, aci);
		satir(ad + " yerden: cubuk acisinda nisangah govdede mi: " + govdede());
		float once = can(id);
		boolean vurdu = tikla();
		float sonra = can(id);
		kontrol(ad + " yerden: cubuga bakip tiklayinca hasar verir", once - sonra, vurdu && sonra >= 0 && sonra < once);
	}

	private boolean govdede() {
		return c.computeOnClient(mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult);
	}

	private static LivingEntity varlik(MinecraftServer sv, int id) {
		return sv.overworld().getEntity(id) instanceof LivingEntity le ? le : null;
	}

	private float can(int id) {
		return s.computeOnServer(sv -> {
			LivingEntity e = varlik(sv, id);
			return e == null || !e.isAlive() ? -1F : e.getHealth();
		});
	}

	private void sil(int id) {
		s.runOnServer(sv -> {
			Entity e = sv.overworld().getEntity(id);
			if (e != null) e.discard();
		});
		c.waitTicks(5);
	}

	/** Sahteyi ölçüm alanının dışına (arkama) götürür: bloğu nişangâha binmesin, hedef adayı olmasın. */
	private void kenaraCek(String ad) {
		s.runOnServer(sv -> bul(sv, ad).snapTo(BEN.x + (ad.equals(DOST) ? 30 : -30), BEN.y, BEN.z + 30, 0, 0));
		c.waitTicks(3);
	}

	/** Saldırı tuşuna bir kez basar. @return vuruş başladı mı (sunucu saldırı sırası) */
	private boolean tikla() {
		s.runOnServer(sv -> st(sv).sonrakiSaldiri = 0);
		c.getInput().pressKey(o -> o.keyAttack);
		c.waitTicks(4);
		boolean vurdu = s.computeOnServer(sv -> st(sv).sonrakiSaldiri > sv.overworld().getGameTime());
		c.waitTicks(20); // ok / mermi ulaşsın
		return vurdu;
	}

	/**
	 * Normal vuruş ölçüm çifti: çubuk açısında önce karşı ölçüm (çubuklar çizilmiyor: hedef yok, hasar yok), sonra gerçek
	 * ölçüm (tıklayınca birim hasar alır). Nişangâh gövdede olmamalı (yoksa vuruş çubuk yolundan gitmez).
	 */
	private void normalVurus(String ad, double yaw, int aci, int id) {
		bakYer(yaw, aci);
		boolean govde = govdede();
		kontrol(ad + ": cubuk acisinda nisangah govdede degil", govde ? 1 : 0, !govde);
		ekran(ad);
		c.runOnClient(mc -> KatmanAnahtari.cubukKapali = true);
		c.waitTicks(10);
		int kapali = c.computeOnClient(mc -> CubukNisani.hedefId());
		float k0 = can(id);
		boolean kvurdu = tikla();
		float k1 = can(id);
		c.runOnClient(mc -> KatmanAnahtari.cubukKapali = false);
		c.waitTicks(10);
		kontrol(ad + ": karsi olcum, cubuk yokken ayni acida vurus yok", kapali + " / hasar " + (k0 - k1) + " / vurdu " + kvurdu,
				kapali == -1 && !kvurdu && k1 >= 0 && k0 - k1 < 0.5);
		int hid = c.computeOnClient(mc -> CubukNisani.hedefId());
		float once = can(id);
		boolean vurdu = tikla();
		float sonra = can(id);
		kontrol(ad + ": cubuga bakip tiklayinca normal vurus hasar verir", (once - sonra) + " (hedef " + hid + "/" + id + ")",
				hid == id && vurdu && sonra >= 0 && sonra < once);
	}

	// --- 1. İnhibitör --------------------------------------------------------------------------------------------------

	private void inhibitorCubugu() {
		Vec3 yer = new Vec3(BEN.x + 9, BEN.y, BEN.z);
		int id = s.computeOnServer(sv -> {
			VadiYapisi y = Sampiyonlar.INHIBITOR.create(sv.overworld(), EntitySpawnReason.EVENT);
			y.snapTo(yer.x, yer.y, yer.z, 0, 0);
			y.kur(VadiYapisi.Tur.INHIBITOR, Takimlar.KIRMIZI, "orta", 4000, 20, 0);
			sv.overworld().addFreshEntity(y);
			sv.getScoreboard().addPlayerToTeam(y.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
			return y.getId();
		});
		c.waitTicks(15);
		int aci = cubukAcisi("inhibitor", -90, id, 0, -50);
		kontrol("inhibitor: nisangah cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci != 99) {
			// Menzilli şampiyonda nişan yardımı (SampiyonlarClient.nisandaki: merkezden genişlik × 0,8 = 4 blok) çubuğun
			// bulunduğu yeri zaten kapsar: tık çubuk olmadan da inhibitöre gider
			secimVeVurus("inhibitor", id, aci);
		}
		sil(id);
	}

	/**
	 * Çubuğu kendi birimiyle üst üste binen büyük birimler (inhibitör, Baron): tık çubuk olmadan da birime gider, etkiden
	 * karşı ölçüm yapılamaz. Ölçülen: çubuk açısında çubuk yolu (nişangâhta gövde yokken normal vuruşun sorduğu seçim)
	 * birimi verir, çubuk çizilmiyorken vermez; tıklayınca birim hasar alır.
	 */
	private void secimVeVurus(String ad, int id, int aci) {
		bakYer(-90, aci);
		ekran(ad);
		int secilen = cubukVurusHedefi();
		c.runOnClient(mc -> KatmanAnahtari.cubukKapali = true);
		c.waitTicks(10);
		int kapali = cubukVurusHedefi();
		float k0 = can(id);
		tikla();
		float k1 = can(id);
		c.runOnClient(mc -> KatmanAnahtari.cubukKapali = false);
		c.waitTicks(10);
		kontrol(ad + ": cubuk yolu birimi secer, cubuk yokken secmez", secilen + " / " + kapali, secilen == id && kapali == -1);
		kontrol(ad + ": cubuk yokken de tik birime gider (cubuk kendi biriminin ustunde)", k0 - k1, k1 >= 0 && k1 < k0);
		float once = can(id);
		boolean vurdu = tikla();
		float sonra = can(id);
		kontrol(ad + ": cubuga bakip tiklayinca normal vurus hasar verir", once - sonra, vurdu && sonra >= 0 && sonra < once);
	}

	/** Baron'un çubuğu gövde kutusunun tepesinde değil, içinde çizilir: bakış çubuktayken kutuyu da keser. */
	private void baronCubugu() {
		Vec3 yer = new Vec3(BEN.x + 8, BEN.y, BEN.z);
		int id = s.computeOnServer(sv -> {
			var e = Epikler.testDogur(sv.overworld(), "baron", yer, 7);
			e.setNoAi(true);
			return e.getId();
		});
		c.waitTicks(15);
		int aci = cubukAcisi("baron", -90, id, 0, -65);
		kontrol("baron: nisangah cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci != 99) {
			bakYer(-90, aci);
			boolean kutuda = c.computeOnClient(mc -> {
				Vec3 goz = mc.player.getEyePosition();
				return mc.level.getEntity(id).getBoundingBox().clip(goz, goz.add(mc.player.getLookAngle().scale(20))).isPresent();
			});
			kontrol("baron: cubuk acisindaki bakis govde kutusunu da keser", kutuda ? 1 : 0, kutuda);
			secimVeVurus("baron", id, aci);
		}
		sil(id);
	}

	private int cubukVurusHedefi() {
		return c.computeOnClient(mc -> {
			LivingEntity e = CubukNisani.rakipVarlik(x -> true);
			return e == null ? -1 : e.getId();
		});
	}

	// --- 2. Epik canavar (normal vuruş + Çarp) --------------------------------------------------------------------------

	private void epikCubugu(String tur, String veriTuru) {
		Vec3 yer = new Vec3(BEN.x + 8, BEN.y, BEN.z);
		int id = s.computeOnServer(sv -> {
			var e = Epikler.testDogur(sv.overworld(), veriTuru, yer, 7);
			e.setNoAi(true); // ben maçtayım: canavar bana vurmasın, yürümesin
			return e.getId();
		});
		c.waitTicks(15);
		yerdenVurus(tur, -90, id);
		s.runOnServer(sv -> varlik(sv, id).setHealth(varlik(sv, id).getMaxHealth()));
		yuksel(id);
		int aci = cubukAcisi(tur, -90, id, 10, -65);
		kontrol(tur + ": nisangah cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci == 99) {
			in();
			sil(id);
			return;
		}
		normalVurus(tur, -90, aci, id);

		// Çarp: yanıma yem (rakip minyon, canavardan yakın). Nişangâhta kimse yoksa Çarp en yakın uygun birimi seçer.
		s.runOnServer(sv -> {
			oyuncu(sv).setAttached(Sampiyonlar.SIHIRDAR_BUYULERI, "tutusturma,carpma");
			SihirdarBuyuleri.antrenmanBeklemeSifirla(oyuncu(sv));
			SihirdarBuyuleri.gonder(oyuncu(sv));
		});
		int yem = s.computeOnServer(sv -> {
			Minyon m = Minyonlar.dogur(sv, Takimlar.KIRMIZI, "orta", Minyon.Tur.KUSATMA, Mac.oyunSuresi());
			m.setNoAi(true);
			m.snapTo(BEN.x, BEN.y, BEN.z + 3, 0, 0); // güneyde: bakış hattımda değil
			return m.getId();
		});
		c.waitTicks(10);
		bakYer(-90, aci);
		float e0 = can(id), y0 = can(yem);
		s.runOnServer(sv -> {
			try {
				Hedefleme.cubukBaslat(oyuncu(sv), -1);
				SihirdarBuyuleri.kullan(oyuncu(sv), 1);
			} finally {
				Hedefleme.bitir();
			}
		});
		c.waitTicks(6);
		float e1 = can(id), y1 = can(yem);
		kontrol(tur + ": karsi olcum, cubuk hedefi yokken Carp epige gitmez (yeme gider)", "epik " + (e0 - e1) + " / yem " + (y0 - y1),
				e1 >= 0 && Math.abs(e0 - e1) < 0.5 && y0 - y1 > 0.5);
		s.runOnServer(sv -> {
			SihirdarBuyuleri.antrenmanBeklemeSifirla(oyuncu(sv));
			varlik(sv, yem).setHealth(varlik(sv, yem).getMaxHealth());
		});
		c.waitTicks(5);
		boolean govde = govdede();
		float e2 = can(id), y2 = can(yem);
		c.getInput().pressKey(SampiyonlarClient.BUYU_TUSLARI[1]);
		c.waitTicks(6);
		float e3 = can(id), y3 = can(yem);
		kontrol(tur + ": Carp cubuk hedefiyle epige gider (yem saglam)", "epik " + (e2 - e3) + " / yem " + (y2 - y3),
				!govde && e3 >= 0 && e2 - e3 > 300 && Math.abs(y2 - y3) < 0.5);
		s.runOnServer(sv -> SihirdarBuyuleri.antrenmanBeklemeSifirla(oyuncu(sv)));
		sil(yem);
		in();
		sil(id);
	}

	// --- 3. Çağrılan birim ----------------------------------------------------------------------------------------------

	/** Rakip şampiyonun çağırdığı Tibbers ({@code Yoldas}). */
	private void cagrilanBirimCubugu() {
		Vec3 yer = new Vec3(BEN.x + 7, BEN.y, BEN.z);
		int id = s.computeOnServer(sv -> {
			Yoldas y = Yoldas.cagir(bul(sv, RAKIP), yer, 0, 3000, 0, 0, 0, 1, 150, 0, 20 * 600);
			y.setNoAi(true);
			return y.getId();
		});
		c.waitTicks(15);
		boolean dusman = c.computeOnClient(mc -> mc.level.getEntity(id) != null && !mc.player.isAlliedTo(mc.level.getEntity(id)));
		kontrol("cagrilan birim: istemcide var ve rakip", dusman ? 1 : 0, dusman);
		int aci = cubukAcisi("tibbers", -90, id, 10, -50);
		kontrol("cagrilan birim: nisangah cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci != 99) normalVurus("tibbers", -90, aci, id);
		sil(id);
	}

	// --- Nexus ----------------------------------------------------------------------------------------------------------

	/** Son karede çizilen yapı çubuğunun dolgu oranı (çizilmediyse -1). */
	private float yapiCubugu(int id) {
		return c.computeOnClient(mc -> KatmanAnahtari.YAPI_CUBUKLARI.getOrDefault(id, -1F));
	}

	private int nexusKur(Vec3 yer) {
		return s.computeOnServer(sv -> {
			Nexus x = Sampiyonlar.NEXUS.create(sv.overworld(), EntitySpawnReason.EVENT);
			x.snapTo(yer.x, yer.y, yer.z, 0, 0);
			sv.overworld().addFreshEntity(x);
			x.canAyarla(5500);
		// Gerçek nexus adını (can sayısı) gövdenin üstünde gösterir (Mac.nexusKoy): çubukla çakışmadığı karede görülür
		x.setCustomName(net.minecraft.network.chat.Component.translatable("sampiyonlar.mac.nexus_adi", 5500, 5500));
		x.setCustomNameVisible(true);
			sv.getScoreboard().addPlayerToTeam(x.getScoreboardName(), Takimlar.takim(sv.getScoreboard(), Takimlar.KIRMIZI));
			return x.getId();
		});
	}

	private void canYap(int id, double oran) {
		s.runOnServer(sv -> varlik(sv, id).setHealth((float) (varlik(sv, id).getMaxHealth() * oran)));
		c.waitTicks(10);
	}

	private void nexusCubugu() {
		boolean kapali = s.computeOnServer(sv -> Nexus.yenilenmeKapali);
		s.runOnServer(sv -> Nexus.yenilenmeKapali = true);
		int id = nexusKur(new Vec3(BEN.x + 9, BEN.y, BEN.z));
		c.waitTicks(15);
		bakYer(-90, -10);
		float tam = yapiCubugu(id);
		kontrol("nexus: can cubugu cizilir, dolu", tam, Math.abs(tam - 1) < 0.01);
		ekran("nexus-dolu");
		canYap(id, 0.4);
		float yarim = yapiCubugu(id);
		kontrol("nexus: can dusunce cubugun dolgusu kisalir", yarim, Math.abs(yarim - 0.4) < 0.02);
		ekran("nexus-hasarli");
		canYap(id, 1);
		int aci = cubukAcisi("nexus", -90, id, 0, -50);
		kontrol("nexus: nisangah cubugundayken sahibi bulunur (aci)", aci, aci != 99);
		if (aci != 99) normalVurus("nexus", -90, aci, id);
		sil(id);

		// Sis: görüş dışında (44 blok, çubuk menzili 48) nexus çubuğu çizilir; aynı yerdeki rakip şampiyon sistedir
		Vec3 uzak = new Vec3(BEN.x, BEN.y, BEN.z - 44);
		int uzakNexus = nexusKur(uzak);
		s.runOnServer(sv -> bul(sv, RAKIP).snapTo(uzak.x + 3, uzak.y, uzak.z + 1, 0, 0));
		int t = bekle(60, sv -> Sis.gizliMi(Takimlar.MAVI, bul(sv, RAKIP)));
		kontrol("sis: ayni yerdeki rakip sampiyonu takimim gormuyor", t, t >= 0);
		bakYer(180, 0);
		c.waitTicks(20);
		boolean gizli = s.computeOnServer(sv -> Sis.gizliMi(Takimlar.MAVI, varlik(sv, uzakNexus)));
		float sisteki = yapiCubugu(uzakNexus);
		kontrol("sis: gorus disindaki nexus gizlenmez, cubugu cizilir (yapilar gibi)", gizli + " / " + sisteki, !gizli && sisteki > 0.99F);
		ekran("nexus-uzak");
		sil(uzakNexus);
		kenaraCek(RAKIP);
		s.runOnServer(sv -> Nexus.yenilenmeKapali = kapali);
	}

	// --- 4. ve 5. Dost hedefli eşya etkinleri ---------------------------------------------------------------------------

	private void esyaVer(String esya) {
		s.runOnServer(sv -> {
			Mac.Istatistik ist = Mac.istatistik(oyuncu(sv));
			ist.esyalar.set(0, esya);
			ist.adetler[0] = esya.isEmpty() ? 0 : 1;
			Dukkan.statlariUygula(oyuncu(sv));
			Dukkan.gonder(oyuncu(sv));
			EsyaPasifleri.aktifBeklemeSifirla(oyuncu(sv));
		});
		c.waitTicks(10);
	}

	/** Dostu 7 blok batıma koyar, çubuğunun açısını bulur. @return açı (yoksa 99) */
	private int dostAcisi(String ad) {
		s.runOnServer(sv -> bul(sv, DOST).snapTo(BEN.x - 7, BEN.y, BEN.z, -90, 0));
		c.waitTicks(20);
		int aci = cubukAcisi(ad, 90, dost, 4, -35);
		kontrol(ad + ": dostun blogu bulundu (aci)", aci, aci != 99);
		if (aci != 99) {
			bakYer(90, aci);
			boolean govde = govdede();
			kontrol(ad + ": nisangah dostun govdesinde degil", govde ? 1 : 0, !govde);
		}
		return aci;
	}

	/** Çubuk hedefi olmadan (sunucu yolu) eşya etkinini kullanır. @return Dukkan.kullan sonucu */
	private String cubuksuzKullan() {
		return s.computeOnServer(sv -> {
			try {
				Hedefleme.cubukBaslat(oyuncu(sv), -1);
				return String.valueOf(Dukkan.kullan(oyuncu(sv), 0));
			} finally {
				Hedefleme.bitir();
			}
		});
	}

	/** Dostu yarı cana indirip yavaşlatır. */
	private void dostuYarala() {
		s.runOnServer(sv -> {
			LivingEntity d = varlik(sv, dost);
			d.setHealth(d.getMaxHealth() * 0.5F);
			KitleKontrol.yavaslat(d, 600, 0.5);
		});
	}

	/** {dostun yavaşlaması, dostun canı} */
	private double[] dostDurumu() {
		return s.computeOnServer(sv -> new double[] {KitleKontrol.yavaslamaOrani(varlik(sv, dost)), varlik(sv, dost).getHealth()});
	}

	private void arit() {
		esyaVer("arindirici_lutuf");
		int aci = dostAcisi("arit");
		if (aci == 99) return;
		dostuYarala();
		double[] k0 = dostDurumu();
		String sonuc = cubuksuzKullan();
		double[] k1 = dostDurumu();
		kontrol("arit: karsi olcum, cubuk hedefi yokken dost arinmaz / iyilesmez", sonuc + " / yavas " + k1[0] + " / can " + (k1[1] - k0[1]),
				Math.abs(k1[0] - 0.5) < 1.0E-6 && Math.abs(k1[1] - k0[1]) < 1);
		s.runOnServer(sv -> EsyaPasifleri.aktifBeklemeSifirla(oyuncu(sv)));
		c.waitTicks(5);
		double[] o = dostDurumu();
		c.getInput().pressKey(SampiyonlarClient.ESYA_TUSLARI[0]);
		c.waitTicks(6);
		double[] p = dostDurumu();
		kontrol("arit: esya tusu cubuk hedefiyle dostu arindirir ve iyilestirir", "yavas " + o[0] + " -> " + p[0] + " / can +" + (p[1] - o[1]),
				Math.abs(o[0] - 0.5) < 1.0E-6 && p[0] < 1.0E-6 && p[1] - o[1] > 1);
		ekran("arit");
		esyaVer("");
		kenaraCek(DOST);
	}

	/**
	 * Andın iki etkisi, ikisi de benim canımda: rakibin dosta verdiği hasarın bir kısmı bana gelir; dostun rakip şampiyona
	 * (kukla) verdiği hasar beni iyileştirir. @return {yönlendirmede kaybettiğim, dostun hasarından kazandığım}
	 */
	private double[] andEtkisi() {
		return s.computeOnServer(sv -> {
			var ben = oyuncu(sv);
			var d = bul(sv, DOST);
			d.setHealth(d.getMaxHealth());
			ben.setHealth(ben.getMaxHealth());
			ben.damageCooldownTime = 0;
			float once = ben.getHealth();
			Hasar.yetenek(bul(sv, RAKIP), d, 500, Hasar.Tur.FIZIKSEL);
			double kayip = once - ben.getHealth();
			ben.setHealth(ben.getMaxHealth() * 0.5F);
			float yarim = ben.getHealth();
			Kukla kukla = Kukla.koy(sv.overworld(), new Vec3(BEN.x + 3, BEN.y, BEN.z + 30), 0, Takimlar.KIRMIZI, false);
			Hasar.yetenek(d, kukla, 500, Hasar.Tur.GERCEK);
			double kazanc = ben.getHealth() - yarim;
			Kukla.temizle(sv);
			ben.setHealth(ben.getMaxHealth());
			return new double[] {kayip, kazanc};
		});
	}

	private void sovalyeAndi() {
		esyaVer("sovalye_andi");
		int aci = dostAcisi("and");
		if (aci == 99) return;
		String sonuc = cubuksuzKullan();
		boolean bagYok = s.computeOnServer(sv -> EsyaPasifleriTank.layik(oyuncu(sv)) == null);
		double[] k = andEtkisi();
		kontrol("and: karsi olcum, cubuk hedefi yokken bag kurulmaz, etki yok", sonuc + " / " + k[0] + " / " + k[1],
				sonuc.contains("and_hedef_yok") && bagYok && Math.abs(k[0]) < 0.01 && Math.abs(k[1]) < 0.01);
		c.getInput().pressKey(SampiyonlarClient.ESYA_TUSLARI[0]);
		c.waitTicks(6);
		boolean bag = s.computeOnServer(sv -> EsyaPasifleriTank.layik(oyuncu(sv)) == bul(sv, DOST));
		kontrol("and: esya tusu cubuk hedefiyle dostu Layik secer", bag ? 1 : 0, bag);
		double[] e = andEtkisi();
		kontrol("and: dosta gelen hasarin bir kismi bana yonlenir", e[0], e[0] > 0.01);
		kontrol("and: dostun sampiyona verdigi hasar beni iyilestirir", e[1], e[1] > 0.01);
		ekran("and");
		esyaVer("");
		kenaraCek(DOST);
	}

	// --- 6. Uzun menzilli hedefli yetenekler ----------------------------------------------------------------------------

	/**
	 * Kayıtlı bütün şampiyonların dört yuvasının nişanı: 40 bloktan uzun {@code HEDEF} menzili yalnız Caitlyn R'de olmalı
	 * ({@link UzakNisanTest} 55 / 70 blokta ölçüyor). Yenisi çıkarsa bu denetim düşer: ona da aynı ölçüm çifti eklenmeli.
	 */
	private void uzunMenzilTaramasi() {
		List<String> uzun = new ArrayList<>(), hatali = new ArrayList<>();
		List<String> enUzunlar = c.computeOnClient(mc -> {
			List<Object[]> l = new ArrayList<>();
			for (Champion sam : ChampionRegistry.all()) {
				for (int slot = 0; slot < 4; slot++) {
					double en = 0;
					// Aktif süre biçimi değiştirebilir (form, ikinci atış, ulti açık): 0, pozitif, negatif
					for (int deger : new int[] {0, 100, -1}) {
						try {
							Nisan n = sam.nisan(slot, new int[] {deger, deger, deger, deger, deger, deger, deger, deger});
							if (n != null && n.tur() == Nisan.Tur.HEDEF) en = Math.max(en, n.menzil());
						} catch (RuntimeException e) {
							hatali.add(sam.id() + ":" + slot + " " + e);
						}
					}
					if (en > 0) l.add(new Object[] {sam.id() + ":" + slot, en});
					if (en > 40) uzun.add(sam.id() + ":" + slot);
				}
			}
			l.sort((a, b) -> Double.compare((double) b[1], (double) a[1]));
			return l.stream().map(a -> a[0] + "=" + String.format("%.1f", (double) a[1])).toList();
		});
		satir("hedefli yetenek menzilleri (blok, " + enUzunlar.size() + " yuva): " + String.join(", ", enUzunlar));
		kontrol("menzil taramasi: hata veren nisan yok", hatali, hatali.isEmpty());
		kontrol("40 bloktan uzun hedefli yetenek yalniz Caitlyn R", uzun, uzun.equals(List.of("serif_nisanci:3")));
	}
}
