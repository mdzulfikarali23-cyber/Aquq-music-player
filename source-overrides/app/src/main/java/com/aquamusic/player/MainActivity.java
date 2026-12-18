package com.aquamusic.player;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.audiofx.Equalizer;
import android.media.audiofx.BassBoost;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;

public class MainActivity extends Activity {
    private static final int REQUEST_AUDIO=41;
    private final int BG=Color.rgb(246,250,255), PANEL=Color.WHITE, AQUA=Color.rgb(35,202,196),
        PURPLE=Color.rgb(112,67,232), DARK=Color.rgb(31,39,66), MUTED=Color.rgb(112,124,151),
        PALE=Color.rgb(231,247,249), LILAC=Color.rgb(241,235,255);
    private final ArrayList<Song> songs=new ArrayList<>();
    private final HashSet<Long> favorites=new HashSet<>(), playlist=new HashSet<>();
    private MediaController player;
    private ListenableFuture<MediaController> controllerFuture;
    private SharedPreferences prefs;
    private LinearLayout root,songList,chips;
    private EditText search;
    private TextView nowTitle,nowArtist,playButton,fullTitle,fullArtist,fullPlay,resumeButton;
    private ImageView miniArt,fullArt;
    private SeekBar fullSeek;
    private int current=-1,viewMode=0;
    private String selectedGroup=null;
    private boolean userSeeking=false;
    private Dialog playerDialog;
    private Equalizer equalizer; private BassBoost bassBoost; private int audioSessionId=0;
    private final Handler handler=new Handler();
    private final BroadcastReceiver audioSessionReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){audioSessionId=i.getIntExtra("sessionId",0);if(audioSessionId>0)initAudioEffects();}
    };
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        prefs=getSharedPreferences("aqua_music",MODE_PRIVATE);
        for(String x:prefs.getStringSet("favorites",new HashSet<>()))try{favorites.add(Long.parseLong(x));}catch(Exception ignored){}
        for(String x:prefs.getStringSet("playlist",new HashSet<>()))try{playlist.add(Long.parseLong(x));}catch(Exception ignored){}
        IntentFilter f=new IntentFilter("com.aquamusic.player.AUDIO_SESSION");
        if(Build.VERSION.SDK_INT>=33)registerReceiver(audioSessionReceiver,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(audioSessionReceiver,f);
        controllerFuture=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,PlaybackService.class))).buildAsync();
        controllerFuture.addListener(()->{try{
            player=controllerFuture.get();
            player.addListener(new Player.Listener(){
                @Override public void onIsPlayingChanged(boolean playing){if(playButton!=null)playButton.setText(playing?"Ⅱ":"▶");if(fullPlay!=null)fullPlay.setText(playing?"Ⅱ":"▶");}
                @Override public void onMediaItemTransition(MediaItem item,int reason){current=player.getCurrentMediaItemIndex();updateNowPlaying();savePlaybackState();}
            });
            if(player.getMediaItemCount()>0){current=player.getCurrentMediaItemIndex();updateNowPlaying();}
        }catch(Exception e){Toast.makeText(this,"Player service could not start.",Toast.LENGTH_LONG).show();}},ContextCompat.getMainExecutor(this));
        buildUi();
        if(hasAudioPermission())loadSongs();else requestAudioPermission();
        handler.post(progressTask);
    }
    private boolean hasAudioPermission(){String p=Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_AUDIO:Manifest.permission.READ_EXTERNAL_STORAGE;return ContextCompat.checkSelfPermission(this,p)==PackageManager.PERMISSION_GRANTED;}
    private void requestAudioPermission(){String p=Build.VERSION.SDK_INT>=33?Manifest.permission.READ_MEDIA_AUDIO:Manifest.permission.READ_EXTERNAL_STORAGE;ActivityCompat.requestPermissions(this,new String[]{p},REQUEST_AUDIO);}
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==REQUEST_AUDIO&&g.length>0&&g[0]==PackageManager.PERMISSION_GRANTED)loadSongs();else Toast.makeText(this,"Allow audio access to find music on your phone.",Toast.LENGTH_LONG).show();}
    private GradientDrawable shape(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(radius);return d;}
    private GradientDrawable gradient(int a,int b,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});d.setCornerRadius(radius);return d;}
    private TextView txt(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,1);return t;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void buildUi(){
        root=col();root.setBackgroundColor(BG);root.setPadding(18,16,18,12);
        ScrollView sc=new ScrollView(this);sc.setFillViewport(true);LinearLayout page=col();sc.addView(page);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout header=row();ImageView logo=new ImageView(this);logo.setImageResource(com.aquamusic.player.R.drawable.aqua_logo);logo.setScaleType(ImageView.ScaleType.CENTER_CROP);LinearLayout.LayoutParams logoLp=new LinearLayout.LayoutParams(54,54);logoLp.setMargins(0,0,12,0);header.addView(logo,logoLp);LinearLayout brand=col();brand.addView(txt("Aqua Music Player",23,PURPLE,true));brand.addView(txt("FEEL THE MUSIC • YOUR WAY",10,MUTED,true));header.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        TextView eq=txt("♫",28,PURPLE,true);eq.setGravity(Gravity.CENTER);eq.setBackground(shape(LILAC,18));header.addView(eq,new LinearLayout.LayoutParams(48,48));eq.setOnClickListener(v->showEqualizer());page.addView(header);
        TextView welcome=txt("Your music library",21,DARK,true);LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(-1,-2);wp.topMargin=22;page.addView(welcome,wp);
        page.addView(txt("All your favourite sounds in one place",13,MUTED,false));
        resumeButton=txt("▶   Continue Listening",14,Color.WHITE,true);resumeButton.setGravity(Gravity.CENTER);resumeButton.setBackground(gradient(AQUA,PURPLE,18));LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,48);rp.topMargin=14;page.addView(resumeButton,rp);resumeButton.setVisibility(prefs.contains("last_song_id")?View.VISIBLE:View.GONE);resumeButton.setOnClickListener(v->resumeLastSession());
        search=new EditText(this);search.setSingleLine(true);search.setTextColor(DARK);search.setHintTextColor(MUTED);search.setHint("⌕   Search songs, albums or singers");search.setTextSize(14);search.setPadding(16,0,16,0);search.setBackground(shape(PANEL,24));LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,52);sp.topMargin=18;page.addView(search,sp);
        search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){selectedGroup=null;renderLibrary();}public void afterTextChanged(android.text.Editable e){}});
        chips=row();LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=18;page.addView(chips,cp);
        songList=col();LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=14;page.addView(songList);
        LinearLayout mini=row();mini.setPadding(12,10,12,10);mini.setBackground(gradient(PURPLE,Color.rgb(68,160,230),20));
        miniArt=new ImageView(this);miniArt.setScaleType(ImageView.ScaleType.CENTER_CROP);miniArt.setImageResource(android.R.drawable.ic_media_play);mini.addView(miniArt,new LinearLayout.LayoutParams(54,54));
        LinearLayout info=col();info.setPadding(12,0,4,0);nowTitle=txt("Choose a song",14,Color.WHITE,true);nowArtist=txt("Nothing playing",11,0xFFE4E9FF,false);info.addView(nowTitle);info.addView(nowArtist);mini.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        TextView prev=miniControl("|◀");mini.addView(prev);playButton=miniControl("▶");mini.addView(playButton);TextView next=miniControl("▶|");mini.addView(next);
        prev.setOnClickListener(v->playPrevious());playButton.setOnClickListener(v->togglePlay());next.setOnClickListener(v->playNext());mini.setOnClickListener(v->openFullPlayer());
        root.addView(mini,new LinearLayout.LayoutParams(-1,-2));setContentView(root);renderLibrary();
    }
    private TextView miniControl(String s){TextView t=txt(s,19,Color.WHITE,true);t.setGravity(Gravity.CENTER);t.setPadding(8,8,8,8);return t;}
    private void renderChips(){
        chips.removeAllViews();String[] labels={"Songs","Albums","Singers","Playlists"};
        for(int i=0;i<labels.length;i++){final int ix=i;TextView t=txt(labels[i],12,viewMode==i?Color.WHITE:MUTED,true);t.setGravity(Gravity.CENTER);t.setPadding(12,10,12,10);t.setBackground(shape(viewMode==i?PURPLE:PANEL,20));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,42,1);p.setMargins(2,0,5,0);chips.addView(t,p);t.setOnClickListener(v->{viewMode=ix;selectedGroup=null;renderLibrary();});}
    }
    private void loadSongs(){
        songs.clear();Uri uri=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] projection={MediaStore.Audio.Media._ID,MediaStore.Audio.Media.TITLE,MediaStore.Audio.Media.ARTIST,MediaStore.Audio.Media.ALBUM_ID,MediaStore.Audio.Media.ALBUM};
        try(Cursor c=getContentResolver().query(uri,projection,MediaStore.Audio.Media.IS_MUSIC+"!=0",null,MediaStore.Audio.Media.TITLE+" COLLATE NOCASE ASC")){
            if(c!=null)while(c.moveToNext()){long id=c.getLong(0);String title=c.getString(1),artist=c.getString(2),album=c.getString(4);songs.add(new Song(id,title==null?"Unknown title":title,artist==null?"Unknown artist":artist,ContentUris.withAppendedId(uri,id),c.getLong(3),album==null?"Unknown album":album));}
        }catch(Exception e){Toast.makeText(this,"Could not read music files.",Toast.LENGTH_SHORT).show();}
        renderLibrary();
    }
    private void renderLibrary(){
        if(songList==null)return;renderChips();songList.removeAllViews();
        String q=search==null?"":search.getText().toString().toLowerCase(Locale.ROOT);
        if(viewMode==1||viewMode==2){
            LinkedHashSet<String> groups=new LinkedHashSet<>();for(Song s:songs){String v=viewMode==1?s.album:s.artist;if(v.toLowerCase(Locale.ROOT).contains(q))groups.add(v);}
            if(selectedGroup!=null){TextView back=txt("‹  All "+(viewMode==1?"Albums":"Singers"),14,PURPLE,true);back.setPadding(4,4,4,14);songList.addView(back);back.setOnClickListener(v->{selectedGroup=null;renderLibrary();});}
            else {for(String group:groups){LinearLayout item=row();item.setPadding(14,12,14,12);item.setBackground(shape(PANEL,18));LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,66);ip.bottomMargin=8;songList.addView(item,ip);TextView icon=txt(viewMode==1?"▣":"♫",22,PURPLE,true);icon.setGravity(Gravity.CENTER);item.addView(icon,new LinearLayout.LayoutParams(46,-1));LinearLayout meta=col();meta.addView(txt(group,15,DARK,true));int count=0;for(Song s:songs)if((viewMode==1?s.album:s.artist).equals(group))count++;meta.addView(txt(count+" songs",11,MUTED,false));item.addView(meta);item.setOnClickListener(v->{selectedGroup=group;renderLibrary();});}return;}
        }
        for(Song s:songs){boolean ok=true;if(viewMode==3&&!playlist.contains(s.id))ok=false;if(viewMode==1&&selectedGroup!=null&&!s.album.equals(selectedGroup))ok=false;if(viewMode==2&&selectedGroup!=null&&!s.artist.equals(selectedGroup))ok=false;
            if(!s.title.toLowerCase(Locale.ROOT).contains(q)&&!s.artist.toLowerCase(Locale.ROOT).contains(q)&&!s.album.toLowerCase(Locale.ROOT).contains(q))ok=false;
            if(ok)addSongRow(s);
        }
        if(songList.getChildCount()==0){TextView empty=txt(songs.isEmpty()?"No music found. Add audio files to your phone.":"No songs in this section yet.",14,MUTED,false);empty.setPadding(10,26,10,26);songList.addView(empty);}
    }
    private void addSongRow(Song s){
        LinearLayout item=row();item.setPadding(10,8,10,8);item.setBackground(shape(PANEL,18));LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,78);ip.bottomMargin=8;songList.addView(item,ip);
        ImageView art=new ImageView(this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setImageResource(android.R.drawable.ic_media_play);art.setBackground(shape(LILAC,12));item.addView(art,new LinearLayout.LayoutParams(58,58));loadArt(s,art);
        LinearLayout info=col();info.setGravity(Gravity.CENTER_VERTICAL);info.setPadding(12,0,4,0);info.addView(txt(s.title,14,DARK,true));info.addView(txt(s.artist+"  •  "+s.album,10,MUTED,false));item.addView(info,new LinearLayout.LayoutParams(0,-2,1));
        TextView fav=txt(favorites.contains(s.id)?"♥":"♡",22,favorites.contains(s.id)?PURPLE:MUTED,true);fav.setPadding(10,8,6,8);item.addView(fav);fav.setOnClickListener(v->{if(!favorites.add(s.id))favorites.remove(s.id);saveIds("favorites",favorites);renderLibrary();});
        item.setOnClickListener(v->playSong(s));item.setOnLongClickListener(v->{if(!playlist.add(s.id))playlist.remove(s.id);saveIds("playlist",playlist);Toast.makeText(this,playlist.contains(s.id)?"Added to playlist":"Removed from playlist",Toast.LENGTH_SHORT).show();return true;});
    }
    private void loadArt(Song s,ImageView image){try{Uri u=ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"),s.albumId);try(android.os.ParcelFileDescriptor fd=getContentResolver().openFileDescriptor(u,"r")){if(fd!=null)image.setImageBitmap(BitmapFactory.decodeFileDescriptor(fd.getFileDescriptor()));}}catch(Exception ignored){}}
    private void saveIds(String key,Set<Long> ids){HashSet<String> out=new HashSet<>();for(Long x:ids)out.add(String.valueOf(x));prefs.edit().putStringSet(key,out).apply();}
    private void playSong(Song s){if(player==null){Toast.makeText(this,"Player is starting…",Toast.LENGTH_SHORT).show();return;}int ix=songs.indexOf(s);if(ix<0)return;current=ix;ArrayList<MediaItem> items=new ArrayList<>();for(Song x:songs)items.add(MediaItem.fromUri(x.uri));player.setMediaItems(items,ix,0);player.prepare();player.play();updateNowPlaying();savePlaybackState();}
    private void savePlaybackState(){if(player==null||player.getMediaItemCount()==0||current<0||current>=songs.size())return;Song s=songs.get(current);prefs.edit().putLong("last_song_id",s.id).putLong("last_position",Math.max(0,player.getCurrentPosition())).apply();if(resumeButton!=null)resumeButton.setVisibility(View.VISIBLE);}
    private void resumeLastSession(){if(player==null){Toast.makeText(this,"Player is still starting. Try again.",Toast.LENGTH_SHORT).show();return;}long id=prefs.getLong("last_song_id",-1L);long position=prefs.getLong("last_position",0L);int ix=-1;for(int i=0;i<songs.size();i++)if(songs.get(i).id==id){ix=i;break;}if(ix<0){Toast.makeText(this,"Previous song is no longer available.",Toast.LENGTH_SHORT).show();return;}current=ix;ArrayList<MediaItem> items=new ArrayList<>();for(Song x:songs)items.add(MediaItem.fromUri(x.uri));player.setMediaItems(items,ix,position);player.prepare();player.play();updateNowPlaying();}
    private void updateNowPlaying(){if(current<0||current>=songs.size())return;Song s=songs.get(current);if(nowTitle!=null){nowTitle.setText(s.title);nowArtist.setText(s.artist);}if(miniArt!=null)loadArt(s,miniArt);if(fullTitle!=null){fullTitle.setText(s.title);fullArtist.setText(s.artist);loadArt(s,fullArt);}}
    private void openFullPlayer(){
        if(current<0||current>=songs.size()){Toast.makeText(this,"Choose a song first.",Toast.LENGTH_SHORT).show();return;}
        playerDialog=new Dialog(this);LinearLayout page=col();page.setPadding(24,30,24,24);page.setGravity(Gravity.CENTER);page.setBackground(gradient(BG,Color.rgb(229,219,255),30));
        LinearLayout top=row();TextView close=txt("⌄",30,PURPLE,true);top.addView(close,new LinearLayout.LayoutParams(0,44,1));TextView label=txt("NOW PLAYING",11,MUTED,true);top.addView(label);page.addView(top);close.setOnClickListener(v->playerDialog.dismiss());
        fullArt=new ImageView(this);fullArt.setScaleType(ImageView.ScaleType.CENTER_CROP);fullArt.setBackground(shape(Color.WHITE,24));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(-1,0,1);ap.setMargins(4,28,4,26);page.addView(fullArt,ap);
        fullTitle=txt("",23,DARK,true);fullTitle.setGravity(Gravity.CENTER);page.addView(fullTitle);fullArtist=txt("",15,MUTED,false);fullArtist.setGravity(Gravity.CENTER);LinearLayout.LayoutParams ar=new LinearLayout.LayoutParams(-1,-2);ar.topMargin=6;page.addView(fullArtist,ar);
        fullSeek=new SeekBar(this);fullSeek.setMax(1000);fullSeek.setProgressTintList(android.content.res.ColorStateList.valueOf(PURPLE));fullSeek.setThumbTintList(android.content.res.ColorStateList.valueOf(AQUA));LinearLayout.LayoutParams sk=new LinearLayout.LayoutParams(-1,-2);sk.topMargin=26;page.addView(fullSeek,sk);
        fullSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean u){userSeeking=u;}public void onStartTrackingTouch(SeekBar b){userSeeking=true;}public void onStopTrackingTouch(SeekBar b){if(player!=null&&player.getDuration()>0)player.seekTo((long)(player.getDuration()*b.getProgress()/1000f));userSeeking=false;}});
        LinearLayout controls=row();controls.setGravity(Gravity.CENTER);TextView prev=playerControl("|◀",false);controls.addView(prev);fullPlay=playerControl("Ⅱ",true);controls.addView(fullPlay);TextView next=playerControl("▶|",false);controls.addView(next);LinearLayout.LayoutParams ctr=new LinearLayout.LayoutParams(-1,-2);ctr.topMargin=18;page.addView(controls,ctr);
        prev.setOnClickListener(v->playPrevious());next.setOnClickListener(v->playNext());fullPlay.setOnClickListener(v->togglePlay());
        TextView eq=txt("♫   Equalizer",13,PURPLE,true);eq.setGravity(Gravity.CENTER);LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,48);ep.topMargin=20;page.addView(eq,ep);eq.setOnClickListener(v->showEqualizer());
        playerDialog.setContentView(page);Window w=playerDialog.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setLayout(-1,-1);}playerDialog.show();if(w!=null)w.setLayout(-1,-1);updateNowPlaying();fullPlay.setText(player!=null&&player.isPlaying()?"Ⅱ":"▶");
    }
    private TextView playerControl(String s,boolean primary){TextView t=txt(s,primary?28:22,primary?Color.WHITE:PURPLE,true);t.setGravity(Gravity.CENTER);t.setBackground(shape(primary?PURPLE:Color.WHITE,60));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(primary?76:58,primary?76:58);p.setMargins(14,0,14,0);t.setLayoutParams(p);return t;}
    private void togglePlay(){if(player==null)return;if(player.getMediaItemCount()==0){if(!songs.isEmpty())playSong(songs.get(0));}else if(player.isPlaying())player.pause();else player.play();}
    private void playNext(){if(player!=null&&player.getMediaItemCount()>0)player.seekToNextMediaItem();}
    private void playPrevious(){if(player!=null&&player.getMediaItemCount()>0){if(player.getCurrentPosition()>3000)player.seekTo(0);else player.seekToPreviousMediaItem();}}
    private final Runnable progressTask=new Runnable(){public void run(){if(player!=null&&player.getDuration()>0){if(!userSeeking&&fullSeek!=null)fullSeek.setProgress((int)(1000f*player.getCurrentPosition()/player.getDuration()));savePlaybackState();}handler.postDelayed(this,1000);}};
    private void initAudioEffects(){try{if(equalizer!=null)equalizer.release();if(bassBoost!=null)bassBoost.release();equalizer=new Equalizer(0,audioSessionId);equalizer.setEnabled(true);bassBoost=new BassBoost(0,audioSessionId);bassBoost.setEnabled(true);}catch(Exception e){Toast.makeText(this,"Equalizer is not supported on this device.",Toast.LENGTH_SHORT).show();}}
    private void showEqualizer(){if(audioSessionId<=0){Toast.makeText(this,"Start playing a song to enable Equalizer.",Toast.LENGTH_SHORT).show();return;}if(equalizer==null)initAudioEffects();if(equalizer==null)return;LinearLayout box=col();box.setPadding(20,12,20,8);box.addView(txt("AQUA SOUND STUDIO",18,PURPLE,true));box.addView(txt("Bass Boost",13,DARK,true));SeekBar bass=new SeekBar(this);bass.setMax(1000);box.addView(bass);bass.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean u){if(bassBoost!=null&&bassBoost.getStrengthSupported())bassBoost.setStrength((short)v);}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});short[] range=equalizer.getBandLevelRange();for(short i=0;i<equalizer.getNumberOfBands();i++){box.addView(txt(Math.round(equalizer.getCenterFreq(i)/1000f)+" Hz",12,MUTED,true));SeekBar band=new SeekBar(this);band.setMax(range[1]-range[0]);band.setProgress(equalizer.getBandLevel(i)-range[0]);final short n=i;box.addView(band);band.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int v,boolean u){equalizer.setBandLevel(n,(short)(v+range[0]));}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});}ScrollView sc=new ScrollView(this);sc.addView(box);new android.app.AlertDialog.Builder(this).setTitle("Equalizer & Bass").setView(sc).setPositiveButton("Done",(d,w)->{}).setNeutralButton("Reset",(d,w)->{if(equalizer!=null)for(short i=0;i<equalizer.getNumberOfBands();i++)equalizer.setBandLevel(i,(short)0);if(bassBoost!=null)bassBoost.setStrength((short)0);}).show();}
    @Override protected void onPause(){super.onPause();savePlaybackState();}
    @Override protected void onDestroy(){savePlaybackState();handler.removeCallbacks(progressTask);try{unregisterReceiver(audioSessionReceiver);}catch(Exception ignored){}try{if(equalizer!=null)equalizer.release();if(bassBoost!=null)bassBoost.release();}catch(Exception ignored){}if(controllerFuture!=null)MediaController.releaseFuture(controllerFuture);super.onDestroy();}
}