package zbs.plugin.config;

import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/** messages.yml의 문구를 화면에 보낼 형태로 바꾼다. */
public final class Messages {

    private Map<String, String> templates;

    public Messages(Map<String, String> templates) {
        this.templates = templates;
    }

    public void replace(Map<String, String> newTemplates) {
        templates = newTemplates;
    }

    /** @param values 이름과 값을 번갈아 적는다. 값은 태그로 해석하지 않는다. */
    public Component get(String key, Object... values) {
        String template = templates.get(key);
        if (template == null) {
            return Component.text(key);
        }
        TagResolver.Builder tags = TagResolver.builder();
        for (int i = 0; i < values.length; i += 2) {
            tags.resolver(Placeholder.unparsed(values[i].toString(), values[i + 1].toString()));
        }
        return MiniMessage.miniMessage().deserialize(template, tags.build());
    }
}
