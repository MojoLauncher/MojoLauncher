package git.artdeell.mojo.prefs;

import android.content.Context;
import android.util.AttributeSet;

import androidx.preference.Preference;

import git.artdeell.mojo.R;
import git.artdeell.mojo.data.DataValue;
import git.artdeell.mojo.data.DataBus;

public class BackButtonPreference extends Preference {
    public BackButtonPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    @SuppressWarnings("unused") public BackButtonPreference(Context context) {
        this(context, null);
    }

    private void init(){
        if(getTitle() == null){
            setTitle(R.string.preference_back_title);
        }
        if(getIcon() == null){
            setIcon(R.drawable.ic_px_arrow_left);
        }
    }


    @Override
    protected void onClick() {
        // It is caught by an ExtraListener in the LauncherActivity
        DataBus.setValue(DataValue.BACK_PREFERENCE, "true");
    }
}
