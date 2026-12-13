package com.kuzencraft.sampiyonlar.client;

import com.kuzencraft.sampiyonlar.network.VurusDurumuPayload;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

/**
 * Normal vuruşun şarjörü (Parti 17 cephanesi; Dört Kurşun 4, Saçma Haydut 2 mermi) yetenek sırasının hemen üstünde: her mermi
 * tek simge (dolu pirinç / boş koyu), özel son mermi ({@code Champion.sonMermiOzel}) kırmızı uçlu. Şarjör dolarken mermilerin
 * yerinde "Yenileniyor 1,8 sn" + dolan çubuk. Ortak: şarjörü olan her şampiyon için çalışır (veri {@link VurusDurumuPayload},
 * sunucu {@code champion/VurusDurumu}, değişince); kalan dolum süresi istemcide paketin geldiği andan sayılır.
 * {@link YetenekHud} panel pozunda çağırır, üstündeki yazıları {@link #yukseklik} kadar yukarı alır. Aynı paketin
 * {@code solTikYuva} alanını sol tık yönlendirmesi ({@code SampiyonlarClient.saldiriTick}) okur; kenar uyarısını
 * {@link KendiDurumHud} {@link #sonMermiSirada} ile sorar.
 */
public final class CephaneHud {
	private CephaneHud() {}

	/** Göstergenin panel üstündeki bant yüksekliği (yerel birim; üstündeki yazılar bu kadar kalkar). */
	public static final int BANT = 13;

	/** Sunucudan son gelen (IstemciDurumu.sifirla BOS'a çeker). */
	public static volatile VurusDurumuPayload durum = VurusDurumuPayload.BOS;
	/** Paketin geldiği istemci tick'i (oyuncunun tickCount'u). */
	private static int alinma;
	/** Testler: alınan paket sayısı; son karede çizilen dolu / boş mermi ve yenileme çubuğu. */
	public static volatile int alinan, sonDolu = -1, sonBos = -1;
	public static volatile boolean sonYenileme;

	/** SampiyonlarClient tek satırla çağırır. */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(VurusDurumuPayload.TYPE, (payload, context) -> al(payload));
	}

	/** Paket (testler de doğrudan çağırır). */
	public static void al(VurusDurumuPayload p) {
		durum = p;
		alinma = simdi();
		alinan++;
	}

	public static void sifirla() {
		durum = VurusDurumuPayload.BOS;
		alinma = 0;
		sonDolu = sonBos = -1;
		sonYenileme = false;
	}

	private static int simdi() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player == null ? 0 : mc.player.tickCount;
	}

	/** Şarjörün şu an dolmasına kalan tick (paketten beri geçen süre düşülür; dolum yoksa 0). */
	public static int dolumKalan() {
		VurusDurumuPayload d = durum;
		if (d.dolumKalan() <= 0) return 0;
		return Math.max(0, d.dolumKalan() - Math.max(0, simdi() - alinma));
	}

	/** Şu anki mermi (dolum paketten sonra bittiyse tam şarjör). */
	public static int kalan() {
		VurusDurumuPayload d = durum;
		return d.dolumKalan() > 0 && dolumKalan() <= 0 ? d.kapasite() : d.kalan();
	}

	/** Gösterge çizilecek mi (şarjörlü şampiyon, alt panel görünür)? */
	public static boolean gorunur() {
		Minecraft mc = Minecraft.getInstance();
		return durum.kapasite() > 0 && AltPanel.gorunur() && mc.player != null && !mc.player.isSpectator();
	}

	/** Gösterge görünürken panel üstündeki yazıların kayması (yerel birim). */
	public static int yukseklik() {
		return gorunur() ? BANT : 0;
	}

	/** Sıradaki mermi özel son mermi mi (Dört Kurşun'un 4. kurşunu; dolum sürmüyor)? Kenar uyarısı bunu sorar. */
	public static boolean sonMermiSirada() {
		VurusDurumuPayload d = durum;
		return d.kapasite() > 1 && d.sonOzel() && dolumKalan() <= 0 && kalan() == 1;
	}

	/** Sol tıkın kullandığı yetenek yuvası (-1: düz vuruş). */
	public static int solTikYuvasi() {
		return durum.solTikYuva();
	}

	/** "1,8" (Türkçe) / "1.8" (İngilizce): bir ondalıklı saniye, oyuncunun dilinin ayırıcısıyla. */
	public static String saniye(int tick) {
		String s = String.format(Locale.ROOT, "%.1f", tick / 20.0);
		String dil = Minecraft.getInstance().getLanguageManager().getSelected();
		return dil != null && dil.startsWith("tr") ? s.replace('.', ',') : s;
	}

	/** Panel pozunda (yerel birim) çizer: yetenek sırasının ortasının üstü. */
	static void ciz(GuiGraphicsExtractor g, Font f) {
		if (!gorunur()) {
			sonDolu = sonBos = -1;
			sonYenileme = false;
			return;
		}
		VurusDurumuPayload d = durum;
		int cx = AltPanel.YETENEK_X + (4 * AltPanel.YETENEK_ARA - 2) / 2;
		int n = d.kapasite();
		int mw = n <= 2 ? 6 : 4, ara = n <= 2 ? 3 : 2, mh = 8;
		int sira = n * mw + (n - 1) * ara;
		int dolum = dolumKalan();
		if (dolum > 0) {
			// Yenileniyor: yazı + soldan dolan çubuk (mermilerin yerinde)
			int bw = Math.max(sira, 46);
			String yazi = I18n.get("sampiyonlar.hud.yenileniyor", saniye(dolum));
			float o = 0.6F;
			int yw = (int) Math.ceil(f.width(yazi) * o);
			int lw = Math.max(bw, yw) + 6, lx = cx - lw / 2;
			g.fill(lx, -BANT, lx + lw, -1, 0xB00A0E12);
			AltPanel.kucukYazi(g, f, yazi, cx - yw / 2F, -BANT + 2, o, 0xFFE8E4D8, true);
			int bx = cx - bw / 2, by = -5;
			double oran = d.dolumToplam() > 0 ? 1 - Math.min(1, dolum / (double) d.dolumToplam()) : 0;
			g.fill(bx, by, bx + bw, by + 3, 0xFF2A3038);
			g.fill(bx, by, bx + (int) Math.round(bw * oran), by + 3, AltPanel.ALTIN);
			sonDolu = 0;
			sonBos = n;
			sonYenileme = true;
			return;
		}
		int kalan = kalan();
		int x0 = cx - sira / 2, y0 = -mh - 3;
		g.fill(x0 - 3, y0 - 2, x0 + sira + 3, y0 + mh + 2, 0xB00A0E12);
		for (int i = 0; i < n; i++) {
			int x = x0 + i * (mw + ara);
			// Atış sırası soldan: atılanlar soldan boşalır, sıradaki mermi en soldaki dolu
			boolean dolu = i >= n - kalan;
			boolean ozel = d.sonOzel() && i == n - 1;
			mermi(g, x, y0, mw, mh, dolu, ozel);
		}
		sonDolu = kalan;
		sonBos = n - kalan;
		sonYenileme = false;
	}

	/** Tek mermi simgesi (özgün çizim): sivri uç, gövde, dip. Boş: koyu oyuk + soluk kenar. */
	private static void mermi(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean dolu, boolean ozel) {
		if (!dolu) {
			g.fill(x, y + 2, x + w, y + h, 0xFF3A4048);
			g.fill(x + 1, y + 3, x + w - 1, y + h - 1, 0xFF14181E);
			g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF3A4048);
			return;
		}
		int uc = ozel ? 0xFFFF4A3A : 0xFFE8B868, ucKoyu = ozel ? 0xFFB02020 : 0xFFB07A30;
		int govde = ozel ? 0xFFF0C860 : 0xFFD4A040, govdeKoyu = 0xFF8A6420;
		g.fill(x + 1, y, x + w - 1, y + 1, ucKoyu); // sivri uç
		g.fill(x, y + 1, x + w, y + 3, uc);
		g.fill(x, y + 3, x + w, y + h - 1, govde);
		g.fill(x + w - 1, y + 3, x + w, y + h - 1, govdeKoyu); // gölge kenarı
		g.fill(x, y + h - 1, x + w, y + h, govdeKoyu); // dip
		if (ozel) g.fill(x - 1, y - 1, x + w + 1, y, 0x80FF4A3A); // özel mermi: üstte ince kırmızı parıltı
	}
}
