package samspill;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;

/** Samler feil som blir logget mens testen kjører. Kjernen stopper en effekt som feiler, så testen ville ellers ikke merket det. */
final class Feilvakt extends AbstractAppender {
	final List<String> feil = new CopyOnWriteArrayList<>();

	private Feilvakt() {
		super("feilvakt", null, null, true, Property.EMPTY_ARRAY);
	}

	static Feilvakt lytt() {
		Feilvakt vakt = new Feilvakt();
		vakt.start();
		((Logger) LogManager.getRootLogger()).addAppender(vakt);
		return vakt;
	}

	void stopp() {
		((Logger) LogManager.getRootLogger()).removeAppender(this);
	}

	@Override
	public void append(LogEvent e) {
		if (!e.getLevel().isMoreSpecificThan(Level.ERROR)) return;
		feil.add(e.getMessage().getFormattedMessage() + (e.getThrown() == null ? "" : " (" + e.getThrown() + ")"));
	}
}
