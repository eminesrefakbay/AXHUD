// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The starting sound rules are spoken in the voice language. Plain Java: run SpokenTranslatorTests.main. Exits 1 on any failure. */
public class SpokenTranslatorTests {
    static int failures = 0, checks = 0;
    static void check(boolean ok, String what) { checks++; if (!ok) { failures++; System.out.println("FAIL: " + what); } }

    static class Rec implements Announcer {
        final List<String> said = new ArrayList<String>();
        public void say(String text, boolean urgent) { said.add(text); }
    }

    public static void main(String[] args) throws Exception {
        I18n.load(I18nTests.FILES, "en");

        // every starting text of every language comes out as the starting text of the voice language
        for (String target : I18n.LANGUAGES) {
            SpokenTranslator t = SpokenTranslator.forLanguage(target);
            List<Rule> to = RuleParser.parse(I18n.text("rules", target)).rules;
            for (String from : I18n.LANGUAGES) {
                List<Rule> fr = RuleParser.parse(I18n.text("rules", from)).rules;
                check(fr.size() == to.size() && fr.size() > 10, "the rules files have the same rules: " + from + " / " + target);
                for (int i = 0; i < fr.size() && i < to.size(); i++) {
                    check(fr.get(i).line == to.get(i).line, "same line for rule " + i + " in " + from + " and " + target);
                    check(t.map(fr.get(i).onTrue).equals(to.get(i).onTrue), from + "->" + target + " rule " + i + " true text: " + t.map(fr.get(i).onTrue) + " / " + to.get(i).onTrue);
                    if (fr.get(i).onFalse != null) check(t.map(fr.get(i).onFalse).equals(to.get(i).onFalse), from + "->" + target + " rule " + i + " false text");
                }
            }
        }

        // known cases
        SpokenTranslator tr = SpokenTranslator.forLanguage("tr");
        check(tr.map("armed").equals("motorlar aktif") && tr.map("disarmed").equals("motorlar kapalı"), "English to Turkish: armed");
        check(tr.map("angle mode").equals("açı modu"), "English to Turkish: angle mode");
        SpokenTranslator en = SpokenTranslator.forLanguage("en");
        check(en.map("motorlar aktif").equals("armed"), "Turkish to English: armed");
        SpokenTranslator de = SpokenTranslator.forLanguage("de");
        check(de.map("motorlar aktif").equals(de.map("armed")) && !de.map("armed").equals("armed"), "Turkish and English both to German");

        // a text of the user is left alone, also an empty or missing one, and a language we do not have
        check(tr.map("my own words").equals("my own words"), "the user's own words are spoken as written");
        check(tr.map("armed now").equals("armed now"), "a changed text is not guessed");
        check(tr.map("") .equals("") && tr.map(null) == null, "empty and null");
        check(SpokenTranslator.forLanguage("xx").size() == 0 && SpokenTranslator.forLanguage(null).size() == 0, "an unknown language translates nothing");
        check(SpokenTranslator.none().map("armed").equals("armed"), "none() changes nothing");

        // placeholders stay in the text
        check(tr.map("battery {cell}").equals("battery {cell}"), "a text with a placeholder that is not a starting text is untouched");

        // the engine speaks the voice language and still fills in the values
        RuleParser.Result p = RuleParser.parse("ch5 >= 1500 -> armed | disarmed\nch6 >= 1500 -> my own words\n");
        Rec rec = new Rec();
        RuleEngine e = new RuleEngine(p, rec);
        e.setTranslator(tr);
        Map<String, Double> v = new HashMap<String, Double>();
        v.put("ch5", 1000.0); v.put("ch6", 1000.0);
        e.update(v, new HashMap<String, String>(), 0);
        v.put("ch5", 2000.0); v.put("ch6", 2000.0);
        e.update(v, new HashMap<String, String>(), 1000);
        e.update(v, new HashMap<String, String>(), 2000);
        check(rec.said.contains("motorlar aktif") && rec.said.contains("my own words") && !rec.said.contains("armed"), "the engine speaks Turkish for a starting text and the user's text as written: " + rec.said);
        RuleEngine plain = new RuleEngine(p, rec = new Rec());
        v.put("ch5", 1000.0);
        plain.update(v, new HashMap<String, String>(), 0);
        v.put("ch5", 2000.0);
        plain.update(v, new HashMap<String, String>(), 1000);
        plain.update(v, new HashMap<String, String>(), 2000);
        check(rec.said.contains("armed"), "without a translator nothing changes: " + rec.said);

        System.out.println("SpokenTranslatorTests: " + checks + " checks, " + failures + " failures");
        if (failures > 0) System.exit(1);
    }
}
