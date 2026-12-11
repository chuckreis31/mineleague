package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.champion.AbilityManager;
import com.kuzencraft.sampiyonlar.client.KuleUyari;
import com.kuzencraft.sampiyonlar.client.PingIstemci;
import com.kuzencraft.sampiyonlar.client.VurusHissi;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.ModSesleri;
import com.kuzencraft.sampiyonlar.mac.Pingler;
import com.kuzencraft.sampiyonlar.mac.Roller;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.network.KuleUyariPayload;
import com.kuzencraft.sampiyonlar.network.ModNetworking;
import com.kuzencraft.sampiyonlar.network.VurusPayload;
import com.kuzencraft.sampiyonlar.network.YetenekKullanPayload;
import com.kuzencraft.sampiyonlar.stat.StatMotoru;
import com.kuzencraft.sampiyonlar.stat.Statlar;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * Ar-Ge 25 P2 arayüz sesleri ({@link ModSesleri}):
 * <ul>
 *   <li>Her kayıtlı mod sesinin istemcide sounds.json satırı ve jar'da .ogg dosyası var.</li>
 *   <li>Maç yokken (sessiz mod) mod sesi çalmaz.</li>
 *   <li>Dükkân al/sat/geri al, yetenek yükseltme, seviye atlama, "hazır değil" (sunucu, kişisel) ve ping (4 aile),
 *       kule uyarısı, menzil dışı (istemci) doğru sesi "Arayüz" (UI) kategorisinde çalar.</li>
 * </ul>
 * Ses aygıtı yoksa (ses motoru yüklenmediyse) çalma denetimi atlanır, dosya denetimi yine yapılır.
 */
@Katman(Katman.HIZLI)
public class ArayuzSesTest extends TestTabani {
	private static final List<Identifier> DUYULAN = Collections.synchronizedList(new ArrayList<>());
	private static final List<String> UI_DISI = Collections.synchronizedList(new ArrayList<>());
	private static final SoundEventListener DINLEYICI = (ses, olay, menzil) -> {
		DUYULAN.add(ses.getIdentifier());
		if (ses.getIdentifier().getNamespace().equals("sampiyonlar") && ses.getSource() != SoundSource.UI) {
			UI_DISI.add(ses.getIdentifier() + "=" + ses.getSource());
		}
	};

	@Override
	public void runTest(ClientGameTestContext context) {
		if (System.getProperty("sampiyonlar.harita") != null) return;
		this.c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;

			// --- 1. Dosyalar: her ses olayı sounds.json'da ve .ogg kaynağı jar'da ---------------------------------------
			List<String> eksik = c.computeOnClient(mc -> {
				List<String> l = new ArrayList<>();
				for (SoundEvent s : ModSesleri.hepsi()) {
					Identifier id = s.location();
					var olay = mc.getSoundManager().getSoundEvent(id);
					if (olay == null) {
						l.add(id + " (sounds.json)");
						continue;
					}
					String yol = "sounds/" + id.getPath().replace('.', '/') + ".ogg";
					if (mc.getResourceManager().getResource(Identifier.fromNamespaceAndPath(id.getNamespace(), yol)).isEmpty()) {
						l.add(id + " (" + yol + ")");
					}
				}
				return l;
			});
			kontrol("her mod sesi sounds.json + .ogg (" + ModSesleri.hepsi().size() + " ses, eksik " + eksik + ")", eksik.size(), eksik.isEmpty());

			c.runOnClient(mc -> mc.getSoundManager().addListener(DINLEYICI));
			try {
				// Ses motoru çalışıyor mu? (aygıtsız makinede dinleyici hiç çağrılmaz)
				DUYULAN.clear();
				c.runOnClient(mc -> mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.01F)));
				c.waitTicks(2);
				boolean motor = !DUYULAN.isEmpty();
				if (!motor) {
					satir("ses motoru yuklenmedi (ses aygiti yok?): calma denetimi ATLANDI");
					bitir("Arayüz sesleri (Ar-Ge 25 P2)");
					return;
				}

				// --- 2. Sessiz mod: maç/şampiyon yokken mod sesi yok -------------------------------------------------
				DUYULAN.clear();
				c.waitTicks(20);
				long modSesi = new ArrayList<>(DUYULAN).stream().filter(i -> i.getNamespace().equals("sampiyonlar")).count();
				kontrol("mac yokken mod sesi calmadi", modSesi, modSesi == 0);

				// --- 3. Sunucu tarafı kişisel arayüz sesleri ----------------------------------------------------------
				s.runOnServer(sv -> {
					VadiNoktalari n = new VadiNoktalari();
					n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, 0);
					n.kirmizi = new VadiNoktalari.Us(80.5, -60, 80.5, 180);
					VadiNoktalari.kaydet(sv, n);
					Roller.sec(oyuncu(sv), "orta");
				});
				s.runCommand("execute as @p run vadi katil mavi");
				String hata = s.computeOnServer(Mac::baslat);
				c.waitTicks(5);
				c.runOnClient(mc -> mc.gui.setScreen(null));
				s.runOnServer(sv -> ModNetworking.sec(oyuncu(sv), "kasif"));
				c.waitTicks(70);
				c.runOnClient(mc -> mc.gui.setScreen(null));
				kontrol("mac basladi (" + hata + ")", hata == null ? 1 : 0, hata == null);

				dene("dukkan al", ModSesleri.DUKKAN_AL, () -> s.runOnServer(sv -> {
					Dukkan.altinVer(oyuncu(sv), 10000);
					Dukkan.satinAl(oyuncu(sv), "uzun_kilic");
				}));
				dene("dukkan sat", ModSesleri.DUKKAN_SAT, () -> s.runOnServer(sv -> Dukkan.sat(oyuncu(sv), 0)));
				s.runOnServer(sv -> Dukkan.satinAl(oyuncu(sv), "uzun_kilic"));
				c.waitTicks(2);
				dene("dukkan geri al", ModSesleri.DUKKAN_GERI_AL, () -> s.runOnServer(sv -> Dukkan.geriAl(oyuncu(sv))));
				dene("yetenek yukselt", ModSesleri.YETENEK_YUKSELT, () -> s.runOnServer(sv -> {
					Statlar st = st(sv);
					st.puan = Math.max(1, st.puan);
					StatMotoru.dereceArtir(oyuncu(sv), st, 0);
				}));
				dene("seviye atla", ModSesleri.SEVIYE_ATLA, () -> s.runOnServer(sv -> StatMotoru.tpVer(oyuncu(sv), st(sv), 1000)));
				dene("hazir degil", ModSesleri.HAZIR_DEGIL, () -> s.runOnServer(sv -> {
					ServerPlayer p = oyuncu(sv);
					st(sv).mana = st(sv).maxMana();
					durum(sv).sayaclar[0] = 200;
					AbilityManager.useAbility(p, new YetenekKullanPayload(0, 0, 0));
				}));

				// --- 4. İstemci tarafı: ping aileleri, kule uyarısı, menzil dışı --------------------------------------
				int[][] pingler = {{Pingler.GENEL}, {Pingler.TEHLIKE}, {Pingler.SALDIR}, {Pingler.KAYIP}};
				for (int[] t : pingler) {
					SoundEvent beklenen = ModSesleri.ping(t[0]);
					dene("ping " + Pingler.ADLAR[t[0]], beklenen, () -> c.runOnClient(mc -> PingIstemci.al(t[0], mc.player.position(), -1, mc.player.getId())));
				}
				Set<SoundEvent> aileler = new LinkedHashSet<>();
				for (int t = 0; t < Pingler.ADLAR.length; t++) aileler.add(ModSesleri.ping(t));
				kontrol("ping turleri 4 ses ailesine dagilir", aileler.size(), aileler.size() == 4);
				dene("kule hedef", ModSesleri.KULE_HEDEF, () -> c.runOnClient(mc -> KuleUyari.al(new KuleUyariPayload(-12345, true))));
				c.runOnClient(mc -> KuleUyari.al(new KuleUyariPayload(-12345, false)));
				dene("menzil disi", ModSesleri.MENZIL_DISI, () -> c.runOnClient(mc -> VurusHissi.al(new VurusPayload(-1, VurusPayload.MENZIL_DISI))));

				kontrol("butun mod sesleri Arayuz (UI) kategorisinde " + UI_DISI, UI_DISI.size(), UI_DISI.isEmpty());
			} finally {
				c.runOnClient(mc -> mc.getSoundManager().removeListener(DINLEYICI));
			}
			bitir("Arayüz sesleri (Ar-Ge 25 P2)");
		} finally {
			Minyonlar.dalgalarKapali = false;
			Dukkan.pasifAltinKapali = false;
		}
	}

	/** İşi yap, birkaç tick bekle, beklenen ses duyuldu mu? */
	private void dene(String ad, SoundEvent beklenen, Runnable is) {
		DUYULAN.clear();
		is.run();
		c.waitTicks(4);
		List<Identifier> l = new ArrayList<>(DUYULAN);
		boolean var = l.contains(beklenen.location());
		kontrol(ad + " -> " + beklenen.location().getPath() + " (duyulan " + l + ")", var ? 1 : 0, var);
	}
}
