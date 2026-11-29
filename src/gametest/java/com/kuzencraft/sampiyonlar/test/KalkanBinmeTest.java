package com.kuzencraft.sampiyonlar.test;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.mac.Dukkan;
import com.kuzencraft.sampiyonlar.mac.Mac;
import com.kuzencraft.sampiyonlar.mac.Minyonlar;
import com.kuzencraft.sampiyonlar.mac.VadiNoktalari;
import com.kuzencraft.sampiyonlar.mac.kalkan.BinmeKalkani;
import com.kuzencraft.sampiyonlar.mac.kalkan.Kalkan;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Vadi kalkanı, binme ve blok etkileşimi katmanları (21 Kasım geri bildirimi G3-7; {@link BinmeKalkani},
 * {@code BlokEtkilesimi}). Sahte yabancı mod ({@link YabanciTestModu}) basamağa sağ tıklayanı kendi oturağına bindirir.
 * Maç dışında: oturtur, modun bloğu çalışır. {@code /vadi baslat} (kalkan): oturan oyuncu indirilir; basamağa sağ tık
 * oturtmaz (yabancı dinleyici hiç çalışmaz), modun bloğu çalışmaz, vanilya şalteri çalışır; oyuncu ve bot tekneye / yabancı
 * oturağa binemez, modun kendi varlığına binme kapısı açık; engellenenler sayılır. Maç iptal: yine oturtur.
 * Ekran: {@code kalkanbinme-oturdu} (maç dışında oturak), {@code kalkanbinme-kalkan} (kalkan altında basamağın yanında ayakta).
 */
@Katman(Katman.ORTA)
public class KalkanBinmeTest extends TestTabani {
	private static final BlockPos BASAMAK = new BlockPos(3, -60, 3), SALTER = new BlockPos(5, -60, 3), DUGME = new BlockPos(7, -60, 3);

	@Override
	public void runTest(ClientGameTestContext context) {
		c = context;
		try (TestSingleplayerContext dunya = context.worldBuilder().create()) {
			dunyaHazirla(dunya);
			Minyonlar.dalgalarKapali = true;
			Dukkan.pasifAltinKapali = true;
			s.runOnServer(sv -> {
				VadiNoktalari n = new VadiNoktalari();
				n.mavi = new VadiNoktalari.Us(0.5, -60, 0.5, -90);
				n.kirmizi = new VadiNoktalari.Us(60.5, -60, 0.5, 90);
				VadiNoktalari.kaydet(sv, n);
			});
			String adim = gercekAd(s);
			s.runCommand("vadi bot ekle kirmizi tas_dev kolay");
			c.waitTicks(5);
			s.runCommand("execute as " + adim + " run vadi katil mavi");
			s.runCommand("setblock 3 -60 3 minecraft:stone_slab");
			s.runCommand("setblock 5 -60 3 minecraft:lever[face=floor]");
			s.runCommand("setblock 7 -60 3 kalkan_yabanci:dugme");
			s.runCommand("tp " + adim + " 3.5 -60 1.5 0 30");
			c.waitTicks(3);

			// --- Maç dışında: yabancı mod oturtur, kendi bloğu çalışır ---
			String once = s.computeOnServer(sv -> {
				YabanciTestModu.etkilesim = YabanciTestModu.dugmeKullanim = 0;
				ServerPlayer p = oyuncu(sv);
				kullan(p, BASAMAK);
				kullan(p, DUGME);
				return arac(p) + " dinleyici=" + YabanciTestModu.etkilesim + " dugme=" + YabanciTestModu.dugmeKullanim;
			});
			c.waitTicks(10);
			c.takeScreenshot("kalkanbinme-oturdu");
			kontrol("mac disinda: yabanci mod basamaga oturtur, kendi blogu calisir", once,
					once.equals("kalkan_yabanci:oturak dinleyici=2 dugme=1"));

			// --- Kalkan (seçim): oturan iner ---
			String hata = s.computeOnServer(Mac::baslat);
			kontrol("baslat: secim", String.valueOf(hata), hata == null && Mac.asama() == Mac.Asama.SECIM);
			c.waitTicks(3);
			c.runOnClient(mc -> mc.gui.setScreen(null));
			int engelOnce = s.computeOnServer(sv -> Kalkan.engellenenEtkilesim());
			String indi = s.computeOnServer(sv -> "kalkan=" + Kalkan.kalkanda(oyuncu(sv)) + " arac=" + arac(oyuncu(sv)));
			kontrol("kalkan: oturan oyuncu indirildi", indi, indi.equals("kalkan=true arac=yok"));

			// --- Kalkan altında: yabancı dinleyici ve yabancı blok çalışmaz, vanilya şalteri çalışır ---
			String kalkan = s.computeOnServer(sv -> {
				YabanciTestModu.etkilesim = YabanciTestModu.dugmeKullanim = 0;
				ServerPlayer p = oyuncu(sv);
				kullan(p, BASAMAK);
				kullan(p, DUGME);
				kullan(p, SALTER);
				return arac(p) + " dinleyici=" + YabanciTestModu.etkilesim + " dugme=" + YabanciTestModu.dugmeKullanim
						+ " salter=" + p.level().getBlockState(SALTER).getValue(LeverBlock.POWERED);
			});
			kontrol("kalkan: basamaga sag tik oturtmaz, yabanci dinleyici ve blok calismaz, vanilya salteri calisir", kalkan,
					kalkan.equals("yok dinleyici=0 dugme=0 salter=true"));

			// --- Doğrudan binme: tekne ve yabancı oturak yok, modun kendi varlığına kapı açık; bot da ---
			String binme = s.computeOnServer(sv -> {
				ServerPlayer p = oyuncu(sv);
				ServerLevel l = p.level();
				Entity tekne = EntityTypes.OAK_BOAT.create(l, EntitySpawnReason.TRIGGERED);
				tekne.snapTo(p.getX() + 2, p.getY(), p.getZ(), 0, 0);
				l.addFreshEntity(tekne);
				Entity oturak = YabanciTestModu.OTURAK.create(l, EntitySpawnReason.TRIGGERED);
				oturak.snapTo(p.getX() - 2, p.getY(), p.getZ(), 0, 0);
				l.addFreshEntity(oturak);
				Entity kukla = Sampiyonlar.KUKLA.create(l, EntitySpawnReason.TRIGGERED);
				boolean tekneyeBindi = p.startRiding(tekne, true, true);
				boolean oturagaBindi = p.startRiding(oturak, true, true);
				ServerPlayer bot = bot(sv);
				boolean botBindi = bot != null && bot.startRiding(tekne, true, true);
				boolean kendiKapisi = !BinmeKalkani.engelle(p, kukla);
				return "tekne=" + tekneyeBindi + " oturak=" + oturagaBindi + " bot=" + (bot == null ? "yok" : botBindi) + " kendi=" + kendiKapisi
						+ " arac=" + arac(p);
			});
			kontrol("kalkan: oyuncu ve bot tekneye/yabanci oturaga binemez, modun varligina kapi acik", binme,
					binme.equals("tekne=false oturak=false bot=false kendi=true arac=yok"));
			int engelSonra = s.computeOnServer(sv -> Kalkan.engellenenEtkilesim());
			kontrol("kalkan: engellenen binme/etkilesim sayildi", engelSonra - engelOnce, engelSonra - engelOnce >= 5);
			s.runCommand("tp " + adim + " 3.5 -60 1.5 0 30");
			c.waitTicks(10);
			c.takeScreenshot("kalkanbinme-kalkan");

			// --- Maç iptal: kalkan kalkar, yine oturtur ---
			s.runOnServer(Mac::iptal);
			c.waitTicks(5);
			String sonra = s.computeOnServer(sv -> {
				YabanciTestModu.etkilesim = 0;
				ServerPlayer p = oyuncu(sv);
				kullan(p, BASAMAK);
				return "kalkan=" + Kalkan.kalkanda(p) + " " + arac(p) + " dinleyici=" + YabanciTestModu.etkilesim;
			});
			kontrol("mac iptal: yine oturtur", sonra, sonra.equals("kalkan=false kalkan_yabanci:oturak dinleyici=1"));
			s.runOnServer(sv -> oyuncu(sv).stopRiding());
			s.runCommand("vadi bot temizle");
		}
		bitir("Kalkan binme");
	}

	/** Boş elle bloğun üstüne sağ tık (sunucuda, paket işleyicisinin çağırdığı yoldan: Fabric olayı + vanilya). */
	private static void kullan(ServerPlayer p, BlockPos pos) {
		BlockHitResult isabet = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.4, 0), Direction.UP, pos, false);
		p.gameMode.useItemOn(p, p.level(), p.getItemInHand(InteractionHand.MAIN_HAND), InteractionHand.MAIN_HAND, isabet);
	}

	private static String arac(ServerPlayer p) {
		Entity v = p.getVehicle();
		return v == null ? "yok" : BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).toString();
	}

	private static ServerPlayer bot(MinecraftServer sv) {
		for (ServerPlayer p : sv.getPlayerList().getPlayers()) if (p instanceof FakePlayer) return p;
		return null;
	}
}
