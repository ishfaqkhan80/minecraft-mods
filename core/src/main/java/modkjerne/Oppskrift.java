package modkjerne;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Innholdet i oppskrift.json. Egne innstillinger for en mod hentes fra {@code data}. */
public record Oppskrift(String id, String navn, String beskrivelse, long seed, Gjenstand gjenstand, JsonObject data) {
	public record Gjenstand(String id, int stabel, float nedkjølingSek) {}

	/** Et tall fra "innstillinger" i oppskriften. */
	public double tall(String navn, double ellers) {
		JsonObject i = data.getAsJsonObject("innstillinger");
		return i != null && i.has(navn) ? i.get(navn).getAsDouble() : ellers;
	}

	static Oppskrift les(Path fil) throws IOException {
		return fra(JsonParser.parseString(Files.readString(fil)).getAsJsonObject());
	}

	static Oppskrift fra(JsonObject o) {
		JsonObject g = o.getAsJsonObject("gjenstand");
		return new Oppskrift(
			o.get("id").getAsString(),
			o.get("navn").getAsString(),
			o.get("beskrivelse").getAsString(),
			o.get("seed").getAsLong(),
			new Gjenstand(
				g.get("id").getAsString(),
				g.has("stabel") ? g.get("stabel").getAsInt() : 1,
				g.has("nedkjøling_sek") ? g.get("nedkjøling_sek").getAsFloat() : 0),
			o);
	}
}
