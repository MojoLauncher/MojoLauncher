package git.artdeell.mojo.modding.modplatforms.api;

import android.util.Log;

import androidx.annotation.NonNull;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.modding.modplatforms.api.modloader.LoaderInstaller;
import git.artdeell.mojo.modding.modplatforms.models.Constants;
import git.artdeell.mojo.modding.modplatforms.models.ModDependency;
import git.artdeell.mojo.modding.modplatforms.models.ModDetail;
import git.artdeell.mojo.modding.modplatforms.models.ModDownload;
import git.artdeell.mojo.modding.modplatforms.models.ModItem;
import git.artdeell.mojo.modding.modplatforms.models.ModSource;
import git.artdeell.mojo.modding.modplatforms.models.SearchFilters;
import git.artdeell.mojo.modding.modplatforms.models.SearchResult;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Group all apis under the same umbrella, as another layer of abstraction
 */
public class CommonApi implements ModdingApi {

    private final ModdingApi mCurseforgeApi;
    private final ModdingApi mModrinthApi;
    private final ModdingApi[] mModpackApis;

    public static final byte PACK_MODRINTH = 1;
    public static final byte PACK_CURSEFORGE = 2;
    public static final byte PACK_UNDEFINED = 0;

    public CommonApi(String curseforgeApiKey) {
        mModrinthApi = new ModrinthApi();
        if ("DUMMY".equals(curseforgeApiKey)) {
            mCurseforgeApi = null;
            mModpackApis = new ModdingApi[]{mModrinthApi};
        } else {
            mCurseforgeApi = new CurseforgeApi(curseforgeApiKey);
            mModpackApis = new ModdingApi[]{mModrinthApi, mCurseforgeApi};
        }
    }

    @Override
    public SearchResult searchMod(SearchFilters searchFilters, SearchResult previousPageResult) {
        CommonApiSearchResult commonApiSearchResult = (CommonApiSearchResult) previousPageResult;
        // If there are no previous page results, create a new array. Otherwise, use the one from the previous page
        SearchResult[] results = commonApiSearchResult == null ?
                new SearchResult[mModpackApis.length] : commonApiSearchResult.searchResults;

        int totalSize = 0;



        Future<?>[] futures = new Future<?>[mModpackApis.length];
        for(int i = 0; i < mModpackApis.length; i++) {
            // If there is an array and its length is zero, this means that we've exhausted the results for this
            // search query and we don't need to actually do the search
            if(results[i] != null && results[i].results.length == 0) continue;
            // If the previous page result is not null (aka the arrays aren't fresh)
            // and the previous result is null, it means that na error has occured on the previous
            // page. We lost contingency anyway, so don't bother requesting.
            if(previousPageResult != null && results[i] == null) continue;
            futures[i] = MojoApplication.sExecutorService.submit(new ApiDownloadTask(i, searchFilters,
                    results[i]));
        }

        if(Thread.interrupted()) {
            cancelAllFutures(futures);
            return null;
        }
        boolean hasSuccessful = false;
        // Count up all the results
        for(int i = 0; i < mModpackApis.length; i++) {
            Future<?> future = futures[i];
            if(future == null) continue;
            try {
                SearchResult searchResult = results[i] = (SearchResult) future.get();
                if(searchResult != null) hasSuccessful = true;
                else continue;
                totalSize += searchResult.totalResultCount;
            }catch (Exception e) {
                cancelAllFutures(futures);
                e.printStackTrace();
                return null;
            }
        }
        if(!hasSuccessful) {
            return null;
        }
        // Then build an array with all the mods
        ArrayList<ModItem[]> filteredResults = new ArrayList<>(results.length);

        // Sanitize returned values
        for(SearchResult result : results) {
            if(result == null) continue;
            ModItem[] searchResults = result.results;
            // If the length is zero, we don't need to perform needless copies
            if(searchResults.length == 0) continue;
            filteredResults.add(searchResults);
        }
        filteredResults.trimToSize();
        if(Thread.interrupted()) return null;

        ModItem[] concatenatedItems = buildFusedResponse(filteredResults);
        if(Thread.interrupted()) return null;
        // Recycle or create new search result
        if(commonApiSearchResult == null) commonApiSearchResult = new CommonApiSearchResult();
        commonApiSearchResult.searchResults = results;
        commonApiSearchResult.totalResultCount = totalSize;
        commonApiSearchResult.results = concatenatedItems;
        return commonApiSearchResult;
    }

    @Override
    public ModDownload[] getDownloads(ModSource item) {
        Log.i("CommonApi", "Invoking getModDetails on item.apiSource="+item.apiSource +" item.id="+item.id);
        return getModpackApi(item.apiSource).getDownloads(item);
    }

    @Override
    public ModDownload[] getDownloads(ModSource item, SearchFilters filters) {
        ModdingApi api = getModpackApi(item.apiSource);
        return api.getDownloads(item, filters);
    }

    @Override
    public ModDownload resolveDependency(ModSource source, ModDependency dep, SearchFilters filters) {
        return getModpackApi(source.apiSource).resolveDependency(source, dep, filters);
    }

    @Override
    public LoaderInstaller installModpack(ModDetail modDetail, int selectedVersion) throws IOException {
        return getModpackApi(modDetail.apiSource).installModpack(modDetail, selectedVersion);
    }

    public LoaderInstaller installLocalModpack(String modpackName, File modpackFile, String icon) throws IOException {
        short s = checkModpack(modpackFile);
        switch (s) {
            case PACK_MODRINTH:
                return mModrinthApi.installLocalModpack(modpackName, modpackFile, icon);
            case PACK_CURSEFORGE:
                if (mCurseforgeApi == null) return null;
                else return mCurseforgeApi.installLocalModpack(modpackName, modpackFile, icon);
            case PACK_UNDEFINED:
                modpackFile.delete();
                return null;
            default:
                return null;
        }
    }

    private @NonNull ModdingApi getModpackApi(int apiSource) {
        switch (apiSource) {
            case Constants.SOURCE_MODRINTH:
                return mModrinthApi;
            case Constants.SOURCE_CURSEFORGE:
                if (mCurseforgeApi == null) return null;
                else return mCurseforgeApi;
            default:
                throw new UnsupportedOperationException("Unknown API source: " + apiSource);
        }
    }

    public static short checkModpack(File outFile) {
        try (ZipFile zipFile = new ZipFile(outFile)) {
            ZipEntry modrinth = zipFile.getEntry("modrinth.index.json");
            ZipEntry curseforge = zipFile.getEntry("manifest.json");
            if (modrinth != null) {
                return CommonApi.PACK_MODRINTH;
            }
            if (curseforge != null) {
                return CommonApi.PACK_CURSEFORGE;
            }
            return CommonApi.PACK_UNDEFINED; // return this if no modpack was detected
        } catch (Exception e) {
            return -1;
        }
    }

    /** Fuse the arrays in a way that's fair for every endpoint */
    private ModItem[] buildFusedResponse(List<ModItem[]> modMatrix){
        int totalSize = 0;

        // Calculate the total size of the merged array
        for (ModItem[] array : modMatrix) {
            totalSize += array.length;
        }

        ModItem[] fusedItems = new ModItem[totalSize];

        int mergedIndex = 0;
        int maxLength = 0;

        // Find the maximum length of arrays
        for (ModItem[] array : modMatrix) {
            if (array.length > maxLength) {
                maxLength = array.length;
            }
        }

        // Populate the merged array
        for (int i = 0; i < maxLength; i++) {
            for (ModItem[] matrix : modMatrix) {
                if (i < matrix.length) {
                    fusedItems[mergedIndex] = matrix[i];
                    mergedIndex++;
                }
            }
        }

        return fusedItems;
    }

    private void cancelAllFutures(Future<?>[] futures) {
        for(Future<?> future : futures) {
            if(future == null) continue;
            future.cancel(true);
        }
    }

    private class ApiDownloadTask implements Callable<SearchResult> {
        private final int mModApi;
        private final SearchFilters mSearchFilters;
        private final SearchResult mPreviousPageResult;

        private ApiDownloadTask(int modApi, SearchFilters searchFilters, SearchResult previousPageResult) {
            this.mModApi = modApi;
            this.mSearchFilters = searchFilters;
            this.mPreviousPageResult = previousPageResult;
        }

        @Override
        public SearchResult call() {
            return mModpackApis[mModApi].searchMod(mSearchFilters, mPreviousPageResult);
        }
    }

    class CommonApiSearchResult extends SearchResult {
        SearchResult[] searchResults = new SearchResult[mModpackApis.length];
    }
}
