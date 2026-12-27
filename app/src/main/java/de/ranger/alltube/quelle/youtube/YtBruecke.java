package de.ranger.alltube.quelle.youtube;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.mediaserviceinterfaces.data.MediaItemMetadata;
import com.liskovsoft.mediaserviceinterfaces.data.PlaylistInfo;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.googlecommon.common.helpers.RetrofitHelper;
import com.liskovsoft.youtubeapi.actions.ActionsService;
import com.liskovsoft.youtubeapi.app.AppService;
import com.liskovsoft.youtubeapi.browse.v2.BrowseService2Wrapper;
import com.liskovsoft.youtubeapi.browse.v2.gen.BrowseHelperKt;
import com.liskovsoft.youtubeapi.browse.v2.gen.TabRenderer;
import com.liskovsoft.youtubeapi.playlist.PlaylistService;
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
import com.liskovsoft.youtubeapi.videoinfo.models.CaptionTrack;
import com.liskovsoft.youtubeapi.videoinfo.models.TranslatedCaptionTrack;
import com.liskovsoft.youtubeapi.videoinfo.models.VideoDetails;
import com.liskovsoft.youtubeapi.videoinfo.models.VideoInfo;
import com.liskovsoft.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat;

import de.ranger.alltube.quelle.Bereich;
import de.ranger.alltube.quelle.Bewertung;

import org.json.JSONObject;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import io.reactivex.Observable;

/**
 * Java, weil AppClient und weitere Bausteine in Kotlin {@code internal} sind; Java sieht sie trotzdem.
 * Blockiert und ist nicht threadsicher: nur über {@code YtZugang} aufrufen.
 */
final class YtBruecke {
    private YtBruecke() {}

    static List<MediaGroup> bereich(Bereich b) {
        ContentService c = YouTubeServiceManager.instance().getContentService();
        switch (b) {
            case GAMING: return alle(c.getGamingObserve());
            case LIVE: return alle(c.getLiveObserve());
            case NACHRICHTEN: return alle(c.getNewsObserve());
            case SPORT: return alle(c.getSportsObserve());
            // Nur die erste Teilantwort: Die übrigen Reihen sind die Themen, siehe startreihen
            default: return c.getHomeObserve().blockingFirst(Collections.emptyList());
        }
    }

    /** Alle Reihen der Startseite mit Namen. */
    static List<MediaGroup> startreihen() { return alle(YouTubeServiceManager.instance().getContentService().getHomeObserve()); }

    /** MediaServiceCore lädt die Folgeseiten nach und liefert die Reihen in mehreren Teilantworten. */
    private static List<MediaGroup> alle(Observable<List<MediaGroup>> teile) {
        List<MediaGroup> alle = new ArrayList<>();
        teile.blockingForEach(alle::addAll);
        return alle;
    }

    static MediaItemMetadata details(String videoId) {
        return YouTubeServiceManager.instance().getMediaItemService().getMetadata(videoId);
    }

    /** Kanal („UC…“, „@name“) oder Playlist („VL…“). */
    static List<MediaGroup> kanal(String id) {
        return YouTubeServiceManager.instance().getContentService().getChannelObserve(id).blockingFirst(Collections.emptyList());
    }

    static List<MediaGroup> sortierungen(String kanalId) {
        List<MediaGroup> l = BrowseService2Wrapper.INSTANCE.getChannelSortingOptions(kanalId);
        return l == null ? Collections.emptyList() : l;
    }

    static MediaGroup playlists() { return BrowseService2Wrapper.INSTANCE.getMyPlaylists(); }

    /** Abos tragen nur einen reloadPageKey; die Kanal-ID steht im Tab, den MediaServiceCore nicht herausgibt. */
    static String kanalId(MediaItem m) {
        if (m.getChannelId() != null) return m.getChannelId();
        try {
            Field f = m.getClass().getDeclaredField("tabItem");
            f.setAccessible(true);
            Object tab = f.get(m);
            if (!(tab instanceof TabRenderer)) return null;
            return YtZugangKt.kanalId(BrowseHelperKt.getBrowseId((TabRenderer) tab), BrowseHelperKt.getParams((TabRenderer) tab));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    // Bewusst die Basisklassen statt der Wrapper: Die legen nebenbei lokale Gruppen an, und nach dem Abmelden blieben Kontodaten zurück.
    private static ActionsService aktionen;
    private static PlaylistService playlists;

    private static ActionsService aktionen() { if (aktionen == null) aktionen = new ActionsService(); return aktionen; }
    private static PlaylistService playlistdienst() { if (playlists == null) playlists = new PlaylistService(); return playlists; }

    static void bewerten(String id, Bewertung b) {
        switch (b) {
            case MAG: aktionen().setLike(id); break;
            case MAG_NICHT: aktionen().setDislike(id); break;
            default: aktionen().removeLike(id);
        }
    }

    static void abonnieren(String kanalId, boolean an) { if (an) aktionen().subscribe(kanalId, null); else aktionen().unsubscribe(kanalId); }

    static List<PlaylistInfo> playlistwahl(String videoId) {
        List<PlaylistInfo> l = playlistdienst().getPlaylistsInfo(videoId);
        return l == null ? Collections.emptyList() : l;
    }

    static void inPlaylist(String playlistId, String videoId, boolean drin) {
        if (drin) playlistdienst().addToPlaylist(playlistId, videoId); else playlistdienst().removeFromPlaylist(playlistId, videoId);
    }

    static void playlistAnlegen(String name, String videoId) { playlistdienst().createPlaylist(name, videoId); }
    static void playlistUmbenennen(String id, String name) { playlistdienst().renamePlaylist(id, name); }
    static void playlistLoeschen(String id) { playlistdienst().removePlaylist(id); }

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

    private static List<Untertitel> untertitel(VideoInfo info) {
        List<Untertitel> l = new ArrayList<>();
        if (info.getCaptionTracks() != null) for (CaptionTrack t : info.getCaptionTracks()) {
            if (t.getBaseUrl() == null || t.getLanguageCode() == null || t.isDubTranscript()) continue;
            l.add(new Untertitel(t.getBaseUrl(), t.getLanguageCode(), t.getName() == null ? t.getLanguageCode() : t.getName(),
                    t.isAutogenerated(), t instanceof TranslatedCaptionTrack));
        }
        return l;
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
                c.getClientName(), c.getClientVersion(), c.getUserAgent(), c.getOsName(), c.getOsVersion(), videoId,
                untertitel(info), d == null ? null : d.getTitle(), info.getStoryboardSpec());
    }
}
