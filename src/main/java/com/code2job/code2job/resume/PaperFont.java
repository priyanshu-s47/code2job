package com.code2job.code2job.resume;

/**
 * The resume fonts. All of them are free to embed. The browser preview loads the same files, see static/css/paper.css.
 * A Word file does not carry its fonts along, so wordName is one that people already have. Otherwise Word shows Times.
 */
public enum PaperFont {
    sans("Liberation Sans", "Arial", "/liberation/LiberationSans-Regular.ttf", "/liberation/LiberationSans-Bold.ttf"),
    serif("Liberation Serif", "Times New Roman", "/liberation/LiberationSerif-Regular.ttf", "/liberation/LiberationSerif-Bold.ttf"),
    lato("Lato", "Calibri", "/META-INF/resources/webjars/lato/0.3.0/font/lato-regular/lato-regular.ttf",
            "/META-INF/resources/webjars/lato/0.3.0/font/lato-bold/lato-bold.ttf"),
    source("Source Sans Pro", "Calibri", "/META-INF/resources/webjars/source-sans-pro/2.0.10/TTF/SourceSansPro-Regular.ttf",
            "/META-INF/resources/webjars/source-sans-pro/2.0.10/TTF/SourceSansPro-Semibold.ttf");

    final String family;
    final String wordName;
    final String regular;
    final String bold;

    PaperFont(String family, String wordName, String regular, String bold) {
        this.family = family;
        this.wordName = wordName;
        this.regular = regular;
        this.bold = bold;
    }
}
