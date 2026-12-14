package org.tomato.wallpaper;

import android.content.Context;
import android.preference.Preference;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;

/** The live preview at the top of the settings list. */
public class PreviewPreference extends Preference {
    public PreviewPreference(Context c, AttributeSet a) {
        super(c, a);
        setSelectable(false);
    }

    @Override
    protected View onCreateView(ViewGroup parent) {
        TomatoPreviewView v = new TomatoPreviewView(getContext());
        int h = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 260,
                getContext().getResources().getDisplayMetrics());
        v.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, h));
        return v;
    }
}
