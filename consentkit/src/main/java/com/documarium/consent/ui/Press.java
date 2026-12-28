package com.documarium.consent.ui;

import com.documarium.consent.core.Choices;
import com.documarium.consent.core.Model;

/** What a touch on a screen does. */
public interface Press {
    void choose(Model.Drawn drawn, String action, Choices custom, String press);

    /** The choices window; {@code marketingFirst} when Do Not Sell or Share opened it. */
    void openChoices(boolean marketingFirst);

    void close();

    void openLink(String url);
}
