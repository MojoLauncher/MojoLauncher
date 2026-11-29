package git.artdeell.mojo.game.launch;

import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.NonNull;

import java.util.HashMap;
import java.util.Map;

public class StringStringMapWrapper implements Parcelable {
    public final Map<String, String> map;

    public static final Creator<StringStringMapWrapper> CREATOR =  new Creator<StringStringMapWrapper>() {
        @Override
        public StringStringMapWrapper createFromParcel(Parcel source) {
            return new StringStringMapWrapper(source);
        }

        @Override
        public StringStringMapWrapper[] newArray(int size) {
            return new StringStringMapWrapper[size];
        }
    };

    public StringStringMapWrapper(Map<String, String> map) {
        this.map = map;
    }

    protected StringStringMapWrapper(Parcel in) {
        int capacity = in.readInt();
        if(capacity == -1) {
            map = null;
            return;
        }

        map = new HashMap<>(capacity);
        for(int i = 0; i < capacity; i++)
            map.put(in.readString(), in.readString());
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(@NonNull Parcel dest, int flags) {
        if(map == null) {
            dest.writeInt(-1);
            return;
        }
        dest.writeInt(map.size());
        for(Map.Entry<String, String> entry : map.entrySet()) {
            dest.writeString(entry.getKey());
            dest.writeString(entry.getValue());
        }
    }
}
