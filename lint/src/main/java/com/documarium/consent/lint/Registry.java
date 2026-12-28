package com.documarium.consent.lint;

import com.android.tools.lint.client.api.IssueRegistry;
import com.android.tools.lint.client.api.Vendor;
import com.android.tools.lint.detector.api.ApiKt;
import com.android.tools.lint.detector.api.Issue;
import java.util.Collections;
import java.util.List;

public final class Registry extends IssueRegistry {
    @Override
    public List<Issue> getIssues() {
        return Collections.singletonList(AutoStartDetector.ISSUE);
    }

    @Override
    public int getApi() {
        return ApiKt.CURRENT_API;
    }

    /**
     * Lint leaves a check out, and says so only quietly, when it is older than the one the check was
     * built with. 14 is the level of Android Gradle plugin 8.2; the check was run under 8.2.2.
     */
    @Override
    public int getMinApi() {
        return 14;
    }

    @Override
    public Vendor getVendor() {
        return new Vendor("Privacy choices banner",
                "https://github.com/documarium/consent-kit-android",
                "https://github.com/documarium/consent-kit-android", "com.documarium:consent");
    }
}
