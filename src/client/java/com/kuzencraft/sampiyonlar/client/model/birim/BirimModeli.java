package com.kuzencraft.sampiyonlar.client.model.birim;

import com.kuzencraft.sampiyonlar.Sampiyonlar;
import com.kuzencraft.sampiyonlar.client.YerlesikBirimRenderer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.Identifier;

/**
 * Yerleşik birimin ({@code champion/YerlesikBirim}: taret, bitki) 3B modeli. Liste yok: bu paketteki her alt sınıf açılışta
 * bulunur ({@link YerlesikBirimRenderer}), {@link #tur()} kimliğiyle sunucunun {@code Tanim} türüne bağlanır. İçerik setinin
 * modelleri {@code icerik/<set>/client/java/.../client/model/birim/} altında; doku {@code textures/model/birim/<tur>.png}
 * (şampiyonun {@code araclar/model/<id>.py} betiği üretir).
 * <p>Model vanilya yaratıkları gibi durur: ayaklar y = 24, öne −Z. Aynı model nesnesi bütün birimlerde kullanılır: poz
 * yalnız {@link YerlesikBirimRenderer.Durum}'dan kurulur, modelde birime özel alan tutulmaz.
 */
public abstract class BirimModeli {
	/** Sunucudaki {@code YerlesikBirim.Tanim} türü. */
	public abstract String tur();

	/** Model ağacı ve doku boyutu. */
	public abstract LayerDefinition tanim();

	public Identifier doku() {
		return Sampiyonlar.id("textures/model/birim/" + tur() + ".png");
	}

	/** Sürekli hareket ve saldırı / uyku / öfke pozu; parçalar başlangıç pozunda gelir. {@code kok} bu türün kökü. */
	public void poz(ModelPart kok, YerlesikBirimRenderer.Durum s) {}
}
