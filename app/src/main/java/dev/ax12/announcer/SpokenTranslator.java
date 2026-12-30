// AX-HUD: video monitor, HUD and voice announcer for the RadioMaster AX12.
// Copyright (C) 2026 eminesrefakbay
// SPDX-License-Identifier: GPL-3.0-or-later
// With the additional permission for the RadioMaster AX SDK described in the LICENSE file.

package dev.ax12.announcer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Speaks the starting sound rules in the voice language, whatever language they were saved in.
 *
 * The saved rules keep their words (so the editor shows what you wrote and nothing is rewritten). The four starting rule files
 * (assets/i18n/rules.<language>.txt) have the same rules in the same order, so the words of rule 5 in German are the words of
 * rule 5 in Turkish. When a rule is about to be spoken and its text is one of the starting words of ANY language, the text of the
 * same rule in the voice language is spoken instead. A text you wrote or changed yourself is not in any starting file and is
 * spoken exactly as written: nothing is guessed. Placeholders ({cell} ...) are in the text, so they work as before.
 * Plain Java, tested on a PC.
 */
public final class SpokenTranslator {

    private final Map<String, String> map;

    private SpokenTranslator(Map<String, String> map) {
        this.map = map;
    }

    /** Nothing is translated. */
    public static SpokenTranslator none() {
        return new SpokenTranslator(new HashMap<String, String>());
    }

    /** @param target the voice language, one of I18n.LANGUAGES. Needs I18n to be loaded (it reads the starting rule files). */
    public static SpokenTranslator forLanguage(String target) {
        Map<String, String> map = new HashMap<String, String>();
        if (target == null || !I18n.isSupported(target)) return new SpokenTranslator(map);
        List<Rule> to = RuleParser.parse(I18n.text("rules", target)).rules;
        Set<String> clash = new HashSet<String>();
        for (String lang : I18n.LANGUAGES) {
            if (lang.equals(target)) continue;
            List<Rule> from = RuleParser.parse(I18n.text("rules", lang)).rules;
            if (from.size() != to.size()) continue;                       // a file that differs in shape is left out, never half-used
            for (int i = 0; i < from.size(); i++) {
                if (from.get(i).line != to.get(i).line) break;            // not the same layout: stop with this language
                add(map, clash, from.get(i).onTrue, to.get(i).onTrue);
                add(map, clash, from.get(i).onFalse, to.get(i).onFalse);
            }
        }
        for (String k : clash) map.remove(k);                            // the same words meaning two things: leave them alone
        return new SpokenTranslator(map);
    }

    private static void add(Map<String, String> map, Set<String> clash, String from, String to) {
        if (from == null || to == null || from.equals(to)) return;
        String old = map.get(from);
        if (old != null && !old.equals(to)) clash.add(from);
        else map.put(from, to);
    }

    /** The text to speak: the voice-language version of a starting text, or the text itself. */
    public String map(String text) {
        if (text == null) return null;
        String m = map.get(text);
        return m != null ? m : text;
    }

    public int size() {
        return map.size();
    }
}
