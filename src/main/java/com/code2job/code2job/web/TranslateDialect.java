package com.code2job.code2job.web;

import org.springframework.stereotype.Component;
import org.thymeleaf.context.ITemplateContext;
import org.thymeleaf.dialect.IPostProcessorDialect;
import org.thymeleaf.engine.AbstractTemplateHandler;
import org.thymeleaf.model.ICloseElementTag;
import org.thymeleaf.model.IOpenElementTag;
import org.thymeleaf.model.IProcessableElementTag;
import org.thymeleaf.model.IStandaloneElementTag;
import org.thymeleaf.model.IText;
import org.thymeleaf.postprocessor.IPostProcessor;
import org.thymeleaf.postprocessor.PostProcessor;
import org.thymeleaf.templatemode.TemplateMode;
import org.unbescape.html.HtmlEscape;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** The last step before a page is sent: swaps English sentences for the visitor's language, keeps links in it, and shows `this` as code. */
@Component
public class TranslateDialect implements IPostProcessorDialect {

    private static Words words;

    public TranslateDialect(Words words) {
        TranslateDialect.words = words;
    }

    @Override
    public String getName() {
        return "translate";
    }

    @Override
    public int getDialectPostProcessorPrecedence() {
        return 1000;
    }

    @Override
    public Set<IPostProcessor> getPostProcessors() {
        return Set.of(new PostProcessor(TemplateMode.HTML, Handler.class, 1000));
    }

    /** Thymeleaf creates one of these for each page. */
    public static class Handler extends AbstractTemplateHandler {

        private static final Set<String> KEEP = Set.of("pre", "code", "textarea", "script", "style");
        private static final List<String> SPOKEN = List.of("placeholder", "aria-label", "title", "content", "label");

        private static final Pattern CODE = Pattern.compile("`([^`]+)`");

        private ITemplateContext context;
        private Words.Language language = Words.LANGUAGES.getFirst();
        private int kept;

        @Override
        public void setContext(ITemplateContext context) {
            super.setContext(context);
            this.context = context;
            if (context.getVariable("lang") instanceof String code) {
                language = Words.language(code);
            }
        }

        private boolean english() {
            return language.code().equals("en");
        }

        @Override
        public void handleText(IText text) {
            boolean hasCode = text.getText().indexOf('`') >= 0;
            if (kept > 0 || english() && !hasCode) {
                super.handleText(text);
                return;
            }
            String before = HtmlEscape.unescapeHtml(text.getText());
            String after = words.say(language.code(), before);
            super.handleText(after.equals(before) && !hasCode ? text
                    : context.getModelFactory().createText(CODE.matcher(HtmlEscape.escapeHtml4Xml(after)).replaceAll("<code>$1</code>")));
        }

        @Override
        public void handleOpenElement(IOpenElementTag tag) {
            if (KEEP.contains(tag.getElementCompleteName())) {
                kept++;
            }
            super.handleOpenElement(english() ? tag : translated(tag));
        }

        @Override
        public void handleStandaloneElement(IStandaloneElementTag tag) {
            super.handleStandaloneElement(english() ? tag : translated(tag));
        }

        @Override
        public void handleCloseElement(ICloseElementTag tag) {
            if (KEEP.contains(tag.getElementCompleteName())) {
                kept--;
            }
            super.handleCloseElement(tag);
        }

        private <T extends IProcessableElementTag> T translated(T tag) {
            var make = context.getModelFactory();
            if (tag.getElementCompleteName().equals("html")) {
                tag = make.setAttribute(make.setAttribute(tag, "lang", language.tag()), "data-prefix", language.prefix());
                return language.rightToLeft() ? make.setAttribute(tag, "dir", "rtl") : tag;
            }
            for (String name : SPOKEN) {
                String value = tag.getAttributeValue(name);
                if (value != null) {
                    String before = HtmlEscape.unescapeHtml(value);
                    String after = words.say(language.code(), before);
                    if (!after.equals(before)) {
                        tag = make.setAttribute(tag, name, HtmlEscape.escapeHtml4Xml(after));
                    }
                }
            }
            String href = tag.getAttributeValue("href");
            if (tag.getElementCompleteName().equals("a") && href != null && href.startsWith("/") && !tag.hasAttribute("hreflang")) {
                tag = make.setAttribute(tag, "href", href.equals("/") ? language.prefix() : language.prefix() + href);
            }
            return tag;
        }
    }
}
