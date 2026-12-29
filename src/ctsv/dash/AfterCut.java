package ctsv.dash;

import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;

/**
 * A settings file after the radio has lost its power. Android writes such a file anew for every change: the old one is put aside as
 * ".bak", the new one is written and is on the storage for sure, and then the old one is deleted. That last step comes to the storage up
 * to five seconds later. When the power goes before, both are there at the next start, and Android believes that the new one is only half
 * written: it takes the old one, and what was set last is gone. So whoever reads a settings file first looks here before Android does.
 * No Android in here, so the tests can cut the power.
 */
final class AfterCut {
    private AfterCut() {
    }

    /** True: both were there and the new one is whole, so the old one is away and the new one counts. */
    static boolean newer(File file) {
        File old = new File(file.getPath() + ".bak");
        try {
            return old.exists() && whole(file) && old.delete();
        } catch (IOException e) {
            // then Android decides, as it always did
            return false;
        }
    }

    /** so often a radio may be switched off in the first seconds with settings that were just restored */
    private static final int TRIES = 3;

    /**
     * Restored settings the launcher can't live with go away again, see Keep.guard(). It crashes with them, and Android starts it again at
     * once: that is the same start of the radio. A radio that was switched off meanwhile says nothing against them. mark: the starts that
     * have begun with them, "" = none. Returns the new mark, null = the settings from before come back.
     */
    static String again(String mark, String boot) {
        String[] was = mark.isEmpty() ? new String[0] : mark.split(" ");
        for (String b : was) if (b.equals("b" + boot) || !b.startsWith("b")) return null;
        return was.length >= TRIES ? null : (mark + " b" + boot).trim();
    }

    /**
     * All of it can be read, from the first letter to the last. A file the power has cut off ends earlier, is empty, or has zeros or something
     * else in it, also in the middle: Android would begin with no settings at all then. What is not known here counts as damaged, and the
     * old one stays.
     */
    private static boolean whole(File file) throws IOException {
        if (!file.exists()) return false;
        try (FileInputStream in = new FileInputStream(file)) {
            SAXParserFactory.newInstance().newSAXParser().parse(in, new Settings());
            return true;
        } catch (SAXException | ParserConfigurationException | RuntimeException e) {
            return false;
        }
    }

    /** What Android writes into such a file, and nothing else: one map, in it a name for everything, and numbers that are numbers. */
    private static final class Settings extends DefaultHandler {
        private int deep;
        private boolean set;

        @Override
        public void startElement(String uri, String local, String q, Attributes a) throws SAXException {
            String kind = q.isEmpty() ? local : q, v = a.getValue("value");
            deep++;
            if (deep == 1 && kind.equals("map") || deep == 3 && set && kind.equals("string")) return;
            if (deep != 2 || a.getValue("name") == null) throw new SAXException(kind);
            set = kind.equals("set");
            // these throw when it is none
            if (kind.equals("int")) Integer.parseInt(v);
            else if (kind.equals("long")) Long.parseLong(v);
            else if (kind.equals("float")) Float.parseFloat(v);
            else if (kind.equals("boolean") ? !"true".equals(v) && !"false".equals(v) : !set && !kind.equals("string") && !kind.equals("null")) throw new SAXException(kind);
        }

        @Override
        public void endElement(String uri, String local, String q) {
            deep--;
        }

        @Override
        public void characters(char[] c, int from, int n) throws SAXException {
            // between two of them is nothing but the end of the line
            if (deep == 1 && !new String(c, from, n).trim().isEmpty()) throw new SAXException("text");
        }
    }
}
