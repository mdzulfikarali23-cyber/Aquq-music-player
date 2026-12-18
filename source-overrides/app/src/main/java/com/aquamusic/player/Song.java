package com.aquamusic.player;
import android.net.Uri;
public class Song {
 public final long id; public final String title; public final String artist; public final Uri uri; public final long albumId; public final String album;
 public Song(long id,String title,String artist,Uri uri,long albumId,String album){this.id=id;this.title=title;this.artist=artist;this.uri=uri;this.albumId=albumId;this.album=album;}
}