package de.ranger.alltube.quelle.youtube;

import com.google.gson.Gson;
import com.liskovsoft.mediaserviceinterfaces.data.CommentGroup;
import com.liskovsoft.youtubeapi.comments.gen.CommentsResult;
import com.liskovsoft.youtubeapi.comments.impl.CommentGroupImpl;

/** Liest eine YouTube-Antwort mit den echten Klassen von MediaServiceCore; in Java, weil sie in Kotlin internal sind. */
final class Kommentarantwort {
    static CommentGroup aus(String json) { return new CommentGroupImpl(new Gson().fromJson(json, CommentsResult.class)); }
}
