package hu.containerglow;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * A menu nyelve. A jarban levo containerglow-language.txt fajl dönti el ("hu" vagy "en"),
 * igy ugyanabbol a kodbol kesz a magyar es az angol jar.
 */
public final class Lang {

	private static final boolean ENGLISH = detectEnglish();

	private Lang() {}

	private static boolean detectEnglish() {
		try (InputStream in = Lang.class.getResourceAsStream("/containerglow-language.txt")) {
			if (in == null) {
				return false;
			}
			return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim().equalsIgnoreCase("en");
		} catch (IOException e) {
			return false;
		}
	}

	public static String t(String hungarian, String english) {
		return ENGLISH ? english : hungarian;
	}
}
