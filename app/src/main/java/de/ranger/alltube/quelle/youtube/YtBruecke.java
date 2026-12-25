package de.ranger.alltube.quelle.youtube;

import com.liskovsoft.mediaserviceinterfaces.ContentService;
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.youtubeapi.common.helpers.AppClient;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;
import com.liskovsoft.youtubeapi.videoinfo.V2.VideoInfoService;
import com.liskovsoft.youtubeapi.videoinfo.models.VideoDetails;
import com.liskovsoft.youtubeapi.videoinfo.models.VideoInfo;
import com.liskovsoft.youtubeapi.videoinfo.models.formats.AdaptiveVideoFormat;

import java.util.ArrayList;
import java.util.List;

/**
 * Java, weil AppClient und weitere Bausteine in Kotlin {@code internal} sind; Java sieht sie trotzdem.
 * Blockiert und ist nicht threadsicher: nur über {@code YtZugang} aufrufen.
 */
final class YtBruecke {
    private YtBruecke() {}

    /** Zahl der Einträge je Bereich: Start, Musik, Gaming, Nachrichten, Live. */
    static int[] bereiche() {
        ContentService c = YouTubeServiceManager.instance().getContentService();
        return new int[]{anzahl(c.getHome()), anzahl(c.getMusicObserve().blockingFirst(java.util.Collections.emptyList())), anzahl(c.getGamingObserve().blockingFirst(java.util.Collections.emptyList())),
                anzahl(c.getNewsObserve().blockingFirst(java.util.Collections.emptyList())), anzahl(c.getLiveObserve().blockingFirst(java.util.Collections.emptyList()))};
    }

    private static int anzahl(List<MediaGroup> gruppen) {
        int n = 0;
        if (gruppen != null) for (MediaGroup g : gruppen) if (g != null && g.getMediaItems() != null) n += g.getMediaItems().size();
        return n;
    }

    /**
     * Immer getVideoInfo, auch angemeldet: getAuthVideoInfo liefert unentschlüsselte URLs. getVideoInfo meldet sich selbst an,
     * sobald ein Konto da ist.
     */
    static Antwort laden(String client, String videoId) {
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
                        f.getAudioTrackId(), f.getLanguage(), f.isDrc(), f.getInit(), f.getIndex()));
            }
        }
        VideoDetails d = info.getVideoDetails();
        long dauerMs = d == null ? 0 : Math.max(0, Helpers.parseLong(d.getLengthSeconds())) * 1000;
        return new Antwort(client, info.getPlayabilityReason(), !info.isUnplayable(), dauerMs, info.isLive(), formate,
                info.getHlsManifestUrl(), info.getServerAbrStreamingUrl(), info.getVideoPlaybackUstreamerConfig(), info.getPoToken(),
                c.getClientName(), c.getClientVersion(), c.getUserAgent(), c.getOsName(), c.getOsVersion(), videoId);
    }
}
