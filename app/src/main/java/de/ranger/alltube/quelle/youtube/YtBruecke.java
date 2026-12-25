package de.ranger.alltube.quelle.youtube;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper;
import com.liskovsoft.youtubeapi.app.AppService;
import com.liskovsoft.youtubeapi.common.helpers.AppClient;
import com.liskovsoft.youtubeapi.common.helpers.PostDataHelper;
import com.liskovsoft.youtubeapi.common.models.impl.mediagroup.SearchSectionMediaGroup;
import com.liskovsoft.youtubeapi.search.v2.SearchApi;
import com.liskovsoft.youtubeapi.search.v2.gen.SearchResult;
import com.liskovsoft.youtubeapi.search.v2.gen.SearchResultHelperKt;
import com.liskovsoft.youtubeapi.search.v2.gen.SearchSection;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.liskovsoft.youtubeapi.service.YouTubeSignInService;
import com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService;
import com.liskovsoft.youtubeapi.videoinfo.models.VideoDetails;
import com.liskovsoft.youtubeapi.videoinfo.models.VideoInfo;
import com.liskovsoft.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat;

import de.ranger.alltube.quelle.Bereich;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Java, weil AppClient und weitere Bausteine in Kotlin {@code internal} sind; Java sieht sie trotzdem.
 * Blockiert und ist nicht threadsicher: nur über {@code YtZugang} aufrufen.
 */
final class YtBruecke {
    private YtBruecke() {}

    /** Zahl der Einträge je Bereich: Start, Musik, Gaming, Nachrichten, Live. */
    static int[] bereiche() {
        YouTubeSignInService.instance().checkAuth();
        ContentService c = YouTubeServiceManager.instance().getContentService();
        return new int[]{anzahl(c.getHomeObserve().blockingFirst(java.util.Collections.emptyList())), anzahl(c.getMusicObserve().blockingFirst(java.util.Collections.emptyList())), anzahl(c.getGamingObserve().blockingFirst(java.util.Collections.emptyList())),
                anzahl(c.getNewsObserve().blockingFirst(java.util.Collections.emptyList())), anzahl(c.getLiveObserve().blockingFirst(java.util.Collections.emptyList()))};
    }

    static List<MediaGroup> bereich(Bereich b) {
        YouTubeSignInService.instance().checkAuth();
        ContentService c = YouTubeServiceManager.instance().getContentService();
        List<MediaGroup> leer = Collections.emptyList();
        switch (b) {
            case MUSIK: return c.getMusicObserve().blockingFirst(leer);
            case GAMING: return c.getGamingObserve().blockingFirst(leer);
            case LIVE: return c.getLiveObserve().blockingFirst(leer);
            case NACHRICHTEN: return c.getNewsObserve().blockingFirst(leer);
            default: return c.getHomeObserve().blockingFirst(leer);
        }
    }

    static MediaItemMetadata details(String videoId) {
        YouTubeSignInService.instance().checkAuth();
        return YouTubeServiceManager.instance().getMediaItemService().getMetadata(videoId);
    }

    private static int anzahl(List<MediaGroup> gruppen) {
        int n = 0;
        if (gruppen != null) for (MediaGroup g : gruppen) if (g != null && g.getMediaItems() != null) n += g.getMediaItems().size();
        return n;
    }

    private static SearchApi suchApi;

    /**
     * Wie SearchService2.getSearch, aber mit eigenem {@code params}: Der Weg über SearchOptions lässt die meisten
     * Filterkombinationen ohne Hinweis fallen.
     */
    static List<MediaGroup> suche(String text, String params) {
        if (suchApi == null) suchApi = RetrofitHelper.create(SearchApi.class);
        String anfrage = "\"query\":" + JSONObject.quote(text) + (params == null ? "" : ",\"params\":\"" + params + "\"");
        SearchResult r = RetrofitHelper.get(suchApi.getSearchResult(PostDataHelper.createQueryTV(anfrage), AppService.instance().getVisitorData()));
        List<SearchSection> abschnitte = r == null ? null : SearchResultHelperKt.getSections(r);
        if (abschnitte == null) return Collections.emptyList();
        List<MediaGroup> gruppen = new ArrayList<>();
        for (SearchSection s : abschnitte) if (s != null) gruppen.add(new SearchSectionMediaGroup(s));
        return gruppen;
    }

    /**
     * Immer getVideoInfo, auch angemeldet: getAuthVideoInfo liefert unentschlüsselte URLs. getVideoInfo meldet sich selbst an,
     * sobald ein Konto da ist.
     */
    static Antwort laden(String client, String videoId) {
        YouTubeSignInService.instance().checkAuth();
        AppClient c = AppClient.valueOf(client);
        VideoInfo info = VideoInfoService.instance().getVideoInfo(c, videoId, null);
        if (info == null) return null;
        List<Formatangabe> formate = new ArrayList<>();
        if (info.getAdaptiveFormats() != null) {
            for (AdaptiveVideoFormat f : info.getAdaptiveFormats()) {
                if (f.getMimeType() == null) continue;
                String url = f.getUrl();
                formate.add(new Formatangabe(f.getITag(), f.getMimeType(), url == null || url.isEmpty() ? null : url, f.getBitrate(),
                        f.getWidth(), f.getHeight(), f.getFps(), Helpers.parseLong(f.getLastModified()), f.getXtags(),
                        f.getAudioTrackId(), f.getLanguage(), f.isDrc(), f.getInit(), f.getIndex(),
                        Math.max(0, Helpers.parseLong(f.getContentLength()))));
            }
        }
        VideoDetails d = info.getVideoDetails();
        long dauerMs = d == null ? 0 : Math.max(0, Helpers.parseLong(d.getLengthSeconds())) * 1000;
        return new Antwort(client, info.getPlayabilityReason(), !info.isUnplayable(), dauerMs, info.isLive(), formate,
                info.getHlsManifestUrl(), info.getServerAbrStreamingUrl(), info.getVideoPlaybackUstreamerConfig(), info.getPoToken(),
                c.getClientName(), c.getClientVersion(), c.getUserAgent(), c.getOsName(), c.getOsVersion(), videoId);
    }
}
