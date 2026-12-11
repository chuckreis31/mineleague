package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.client.VurusHissi;
import com.kuzencraft.sampiyonlar.client.efekt.SavasYazilari;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import com.kuzencraft.sampiyonlar.stat.Hasar;
import com.kuzencraft.sampiyonlar.stat.SavasSayilari;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import com.kuzencraft.sampiyonlar.champion.Takimlar;
import com.kuzencraft.sampiyonlar.mac.Sis;

/**
 * Ar-Ge 23 A4 uçan savaş sayıları: fiziksel (turuncu), büyü (mor), gerçek (beyaz), iyileşme (yeşil "+"), alınan hasar ("-"),
 * kritik (vuruş hissi KRITIK → "!" ve kızıl); can yenilenmesi yazılmaz; sisteki hedefe vurunca sayı gelmez; istemci ayarı
 * kapalıyken hiçbir sayı eklenmez; maç sıfırlanınca bekleyenler silinir. Sayı LoL canı = sunucudaki gerçek kayıp.
 */
@Katman(Katman.ORTA)
public class SavasSayilariTest extends GorunumOrtak {
	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			macKur(List.of());
			rakipKur(); // alınan hasarın kaynağı (sahte oyuncu hasar hattından hasar almaz: hedef kukla)
			int id = kukla(0, ACIK.z - BEN.z);
			c.waitTicks(10);
			c.runOnClient(mc -> {
				SavasYazilari.ayarla(true);
				SavasYazilari.SON.clear();
			});

			float fiz = vur(Hasar.Tur.FIZIKSEL);
			String y = son();
			kontrol("fiziksel: turuncu, miktar = gercek kayip", y, y.equals(Math.round(fiz) + "@" + hex(SavasYazilari.FIZIKSEL)));
			float buyu = vur(Hasar.Tur.BUYU);
			y = son();
			kontrol("buyu: mor", y, y.equals(Math.round(buyu) + "@" + hex(SavasYazilari.BUYU)));
			float gercek = vur(Hasar.Tur.GERCEK);
			y = son();
			kontrol("gercek: beyaz", y, y.equals(Math.round(gercek) + "@" + hex(SavasYazilari.GERCEK)));
			ekran("sayilar");

			// Kritik: vuruş hissi KRITIK (sunucu hasardan hemen sonra yollar) → büyük, "!"
			c.runOnClient(mc -> VurusHissi.al(new VurusPayload(kuklaId, VurusPayload.KRITIK)));
			float kritik = vur(Hasar.Tur.FIZIKSEL);
			y = son();
			kontrol("kritik: ! ve kizil", y, y.equals(Math.round(kritik) + "!@" + hex(SavasYazilari.KRITIK)));

			// Alınan hasar: kendi üstümde "-"
			float alinan = s.computeOnServer(sv -> Hasar.yetenek(bul(sv, RAKIP), oyuncu(sv), 120, Hasar.Tur.BUYU));
			c.waitTicks(3);
			y = son();
			kontrol("alinan hasar: - onekli", y, y.equals("-" + Math.round(alinan) + "@" + hex(SavasYazilari.BUYU)));

			// İyileşme yeşil; can yenilenmesi yazılmaz
			s.runOnServer(sv -> oyuncu(sv).heal(80));
			c.waitTicks(3);
			y = son();
			kontrol("iyilesme: yesil +", y, y.startsWith("+") && y.endsWith("@" + hex(SavasYazilari.IYILESME)));
			int once = sayi();
			s.runOnServer(sv -> {
				oyuncu(sv).setHealth(oyuncu(sv).getMaxHealth() - 200);
				SavasSayilari.yenilenme(() -> oyuncu(sv).heal(60));
			});
			c.waitTicks(3);
			kontrol("can yenilenmesi yazilmaz", sayi() - once, sayi() == once);

			// Sis: sisteki hedefe vurunca bana sayı gelmez (hasar yine işler)
			s.runOnServer(sv -> kuklaVarlik(sv, id).snapTo(SIS.x, SIS.y, SIS.z, 0, 0));
			int t = bekle(60, sv -> Sis.gizliMi(Takimlar.MAVI, kuklaVarlik(sv, id)));
			kontrol("kukla siste", t, t >= 0);
			once = sayi();
			float sisteKayip = s.computeOnServer(sv -> Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, id), 100, Hasar.Tur.FIZIKSEL));
			c.waitTicks(4);
			kontrol("sisteki hedefin sayisi gelmez (hasar islendi)", sisteKayip, sayi() == once && sisteKayip > 0);
			s.runOnServer(sv -> kuklaVarlik(sv, id).snapTo(ACIK.x, ACIK.y, ACIK.z, 180, 0));
			bekle(60, sv -> !Sis.gizliMi(Takimlar.MAVI, kuklaVarlik(sv, id)));

			// Ayar kapalı: sayı eklenmez
			c.runOnClient(mc -> SavasYazilari.ayarla(false));
			once = sayi();
			vur(Hasar.Tur.FIZIKSEL);
			kontrol("ayar kapali: sayi yok", sayi() - once, sayi() == once);
			c.runOnClient(mc -> SavasYazilari.ayarla(true));

			// Sıfırlama: aynı tick'te bekleyen olay maç sıfırlanınca gitmez
			int giden = s.computeOnServer(sv -> {
				SavasSayilari.temizle();
				Hasar.yetenek(oyuncu(sv), kuklaVarlik(sv, id), 50, Hasar.Tur.GERCEK);
				com.kuzencraft.sampiyonlar.mac.Mac.iptal(sv);
				return SavasSayilari.gonderilen;
			});
			c.waitTicks(3);
			int sonra = s.computeOnServer(sv -> SavasSayilari.gonderilen);
			kontrol("mac sifirlaninca bekleyen sayi gitmez", sonra, giden == 0 && sonra == 0);
			kapat();
		}
		bitir("Savas sayilari");
	}

	private int kuklaId;

	@Override
	protected int kukla(double dx, double dz) {
		kuklaId = super.kukla(dx, dz);
		return kuklaId;
	}

	/** Kuklaya hasar; sayının gelmesini bekler. @return gerçek kayıp (LoL canı) */
	private float vur(Hasar.Tur tur) {
		int once = sayi();
		float k = s.computeOnServer(sv -> {
			var f = kuklaVarlik(sv, kuklaId);
			f.setHealth(f.getMaxHealth());
			return (float) Hasar.lolCan(f, Hasar.yetenek(oyuncu(sv), f, 150, tur));
		});
		for (int i = 0; i < 10 && sayi() == once; i++) c.waitTick();
		return k;
	}

	private int sayi() {
		return c.computeOnClient(mc -> SavasYazilari.SON.size());
	}

	private String son() {
		return c.computeOnClient(mc -> SavasYazilari.SON.isEmpty() ? "" : SavasYazilari.SON.get(SavasYazilari.SON.size() - 1));
	}

	private static String hex(int renk) {
		return Integer.toHexString(renk);
	}
}
