package com.documarium.consent.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.view.View;
import android.widget.Button;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

/** The row of choices breaks where the website's does. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class ButtonRowTest {
    @Test
    public void aLongFirstLabel_takesTheTopLine_andTheOtherTwoShareTheNext() {
        Context context = RuntimeEnvironment.getApplication();
        ButtonRow row = new ButtonRow(context, new Ui(context, "light", false));
        for (String label : new String[] {"Save exactly the things I chose", "Reject", "Accept"}) {
            Button b = new Button(context);
            b.setAllCaps(false);
            b.setText(label);
            row.addView(b);
        }
        float save = ((Button) row.getChildAt(0)).getPaint().measureText(
                "Save exactly the things I chose");
        // Wide enough for the first label on a line of its own, far too narrow for half of it.
        int width = (int) save + row.getChildAt(0).getPaddingLeft()
                + row.getChildAt(0).getPaddingRight() + 8;
        row.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        row.layout(0, 0, width, row.getMeasuredHeight());
        View first = row.getChildAt(0);
        View second = row.getChildAt(1);
        View third = row.getChildAt(2);
        assertEquals(width, first.getWidth());
        assertTrue(second.getTop() > first.getTop());
        assertEquals(second.getTop(), third.getTop());
    }
}
