package git.artdeell.mojo.modding.modplatforms.models;

import androidx.annotation.NonNull;

public class ModDependency {
    public final String projectId;
    public final String versionId;
    public final boolean required;


    public ModDependency(String projectId, String versionId, boolean required) {
        this.projectId = projectId;
        this.versionId = versionId;
        this.required = required;
    }

    @NonNull
    @Override
    public String toString() {
        return "ModDependency{" +
                "projectId='" + projectId + '\'' +
                ", versionId='" + versionId + '\'' +
                ", required=" + required +
                '}';
    }
}
