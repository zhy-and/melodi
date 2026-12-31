package com.extraordinary.weaves.tendency.core;

import static com.extraordinary.weaves.tendency.event.AppEvent.REFRESH_MUSIC_HOME_MPS_PLAYING;
import static com.extraordinary.weaves.tendency.event.AppEvent.REFRESH_MUSIC_LOADING;

import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import com.extraordinary.interstings.studios.utils.MusicStateHolder;
import com.extraordinary.weaves.tendency.PreferencesManager;
import com.extraordinary.weaves.tendency.bean.IMediaService;
import com.extraordinary.weaves.tendency.bean.Music;
import com.extraordinary.weaves.tendency.event.AppEvent;
import com.extraordinary.weaves.tendency.global.AppConfig;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import dora.db.builder.WhereBuilder;
import dora.db.dao.DaoFactory;
import dora.db.dao.OrmDao;
import com.blankj.utilcode.util.LogUtils;
import com.jeremyliao.liveeventbus.LiveEventBus;

import dora.util.TextUtils;
import dora.util.ToastUtils;

/**
 * 音乐播放流程控制。
 */
public class MusicControl implements MediaPlayer.OnCompletionListener, AppConfig {

    private final Random mRandom;
    private int mPlayMode;
    private final MediaPlayer mMediaPlayer;
    private final List<Music> mPlaylist;
    private final Context mContext;
    private int mCurPlayIndex;
    private int mPlayState;
    private int mPendingProgress;
    private Music mCurMusic;
    private boolean mPlaying;
    private volatile Runnable playbackChanged;

    public void setPlaybackChangedListener(Runnable listener) {
        playbackChanged = listener;
    }

    private final AudioManager mAudioManager;
    private final OrmDao<Music> mDao;
    private final PreferencesManager mPrefsManager;

    public MusicControl(Context context) {
        this.mContext = context;
        this.mAudioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        this.mPrefsManager = new PreferencesManager(context);
        this.mPlayMode = MPM_LIST_LOOP_PLAY;    //默认列表循环
        this.mPlayState = MPS_NO_FILE;  //默认没有音频文件播放
        this.mCurPlayIndex = -1;
        this.mPlaylist = new ArrayList<>();
        this.mDao = DaoFactory.INSTANCE.getDao(Music.class);
        this.mMediaPlayer = new MediaPlayer();
        this.mMediaPlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
        this.mMediaPlayer.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK); //播放音频的时候加锁，防止CPU休眠
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        this.mMediaPlayer.setAudioAttributes(attrs);
        this.mMediaPlayer.setOnCompletionListener(this);
        this.mRandom = new Random();
        this.mRandom.setSeed(System.currentTimeMillis());
        mMediaPlayer.setOnInfoListener((mp, what, extra) -> {
            Log.d("PlayerInfo", "Info: " + what);
            return true;
        });

    }

    /**
     * 设置重低音参数。
     *
     * @param strength
     */
    public void setBassBoost(int strength) {
        int audioSessionId = mMediaPlayer.getAudioSessionId();
        BassBoost bassBoost = new BassBoost(0, audioSessionId);
        BassBoost.Settings settings = new BassBoost.Settings();
        settings.strength = (short) strength;
        bassBoost.setProperties(settings);
        bassBoost.setEnabled(true);
        bassBoost.setParameterListener(new BassBoost.OnParameterChangeListener() {
            @Override
            public void onParameterChange(BassBoost effect, int status, int param, short value) {
                LogUtils.i("重低音参数改变");
            }
        });
    }

    /**
     * 获取均衡器支持的频率。
     *
     * @return
     */
    public int[] getEqualizerFreq() {
        int audioSessionId = mMediaPlayer.getAudioSessionId();
        Equalizer equalizer = new Equalizer(0, audioSessionId);
        short bands = equalizer.getNumberOfBands();
        int[] freqs = new int[bands];
        for (short i = 0; i < bands; i++) {
            int centerFreq = equalizer.getCenterFreq(i) / 1000;
            freqs[i] = centerFreq;
        }
        return freqs;
    }

    /**
     * 设置均衡器。
     *
     * @param bandLevels
     */
    public void setEqualizer(int[] bandLevels) {
        int audioSessionId = mMediaPlayer.getAudioSessionId();
        Equalizer equalizer = new Equalizer(1, audioSessionId);
        // 获取均衡控制器支持最小值和最大值
        short minEQLevel = equalizer.getBandLevelRange()[0];//第一个下标为最低的限度范围
        short maxEQLevel = equalizer.getBandLevelRange()[1];  // 第二个下标为最高的限度范围
        int distanceEQLevel = maxEQLevel - minEQLevel;
        int singleEQLevel = distanceEQLevel / 25;
        for (short i = 0; i < bandLevels.length; i++) {
            equalizer.setBandLevel(i, (short) (singleEQLevel * bandLevels[i]));
        }
        equalizer.setEnabled(true);
        equalizer.setParameterListener(new Equalizer.OnParameterChangeListener() {
            @Override
            public void onParameterChange(Equalizer effect, int status, int param1, int param2, int value) {
                LogUtils.i("均衡器参数改变:" + status + "," + param1 + "," + param2 + "," + value);
            }
        });
    }

    /**
     * 保存收藏。
     *
     * @param music
     */
    private void saveFavorite(Music music) {
        music.favorite = 1;
        mDao.update(WhereBuilder.Companion.create().addWhereEqualTo("_id", music.id), music);
    }

    /**
     * 保存最近播放。
     *
     * @param music
     */
    private void saveLatest(Music music) {
        //更新本地缓存歌曲
        music.lastPlayTime = System.currentTimeMillis();
        mDao.update(WhereBuilder.Companion.create().addWhereEqualTo("_id", music.id), music);
    }

    /**
     * 设置播放。
     *
     * @param playState
     */
    public void setPlaying(int playState) {
        switch (playState) {
            case MPS_PLAYING:
                mPlaying = true;
                break;
            default:
                mPlaying = false;
        }
    }

    /**
     * 设置当前播放的歌曲。
     *
     * @param music
     * @return
     */
    public boolean loadCurMusic(Music music) {
        if (prepare(seekPosById(mPlaylist, music.songId))) {
            this.mCurMusic = music;
            return true;
        }
        return false;
    }

    /**
     * 修改当前播放歌曲的信息。
     *
     * @param music
     * @return
     */
    public void setCurMusic(Music music) {
        if (mCurPlayIndex < 0 || mCurPlayIndex >= mPlaylist.size()) return;
        this.mPlaylist.set(mCurPlayIndex, music);
        this.mCurMusic = music;
    }

    /**
     * 缓冲准备。
     *
     * @param pos
     * @return
     */
    public boolean prepare(int pos) {
        LiveEventBus.get(REFRESH_MUSIC_LOADING,Boolean.class).post(true);
        if (pos < 0 || pos >= mPlaylist.size()) {
            ToastUtils.showShort(mContext, "无法播放此音乐");
            return false;
        }

        Music music = mPlaylist.get(pos);
        if (music == null) {
            return false;
        }
        mCurPlayIndex = pos;
        mPendingProgress = 0;
        if (mPrefsManager.getBassBoost()) {
            setBassBoost(1000);
        } else {
            setBassBoost(1);
        }
        if (!mPrefsManager.getEqualizerDecibels().equals("")) {
            int[] equalizerFreq = getEqualizerFreq();
            int[] decibels = new int[equalizerFreq.length];
            String[] values = mPrefsManager.getEqualizerDecibels().split(",");
            for (int i = 0; i < decibels.length; i++) {
                decibels[i] = Integer.valueOf(values[i]);
            }
            setEqualizer(decibels);
        }
        final boolean[] isFirst = {false};
        String path = mPlaylist.get(pos).data;
        if (TextUtils.isNotEmpty(path)) {
            try {

                        try {
                            LiveEventBus.get(AppEvent.REFRESH_MUSIC_LOADING,Boolean.class).post(true);
                            resetPlayer();
                            mPlayState = MPS_PREPARE;
                            mMediaPlayer.setDataSource(path);

                            if (path.startsWith("http")) {


                                mMediaPlayer.setOnBufferingUpdateListener((mp, percent) -> {

                                    if (percent >= 50 && !isFirst[0]){
                                        LiveEventBus.get(AppEvent.REFRESH_MUSIC_LOADING,Boolean.class).post(false);

                                        mPlayState = MPS_PLAYING;
                                        isFirst[0] = true;
                                        LogUtils.e("durs","---"+mp.getDuration());
                                        Music currentMusic = music;
                                        if (currentMusic != null && !TextUtils.isEmpty(currentMusic.data)) {
                                            // 获取 duration
                                            int duration = mp.getDuration(); // 毫秒
                                            if (duration > 0) {
                                                // 更新歌曲时长
                                                currentMusic.duration = duration;
                                                setCurMusic(currentMusic);
                                            }
                                        }
                                    }

                                });
                                mMediaPlayer.setOnInfoListener((mp, what, extra) -> {
                                    if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END){

                                    }
                                    return true;
                                });

                                mMediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                        .setUsage(AudioAttributes.USAGE_MEDIA)
                                        .build());
                                mMediaPlayer.prepareAsync();

                                mMediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                                    @Override
                                    public void onPrepared(MediaPlayer mp) {
//
                                        mPlayState = MPS_PREPARE;
                                        sendMusicPlayBroadcast();
                                        if (!mMediaPlayer.isPlaying()) {  // 确保不会重复start
                                            mp.start();
                                            mPlayState = MPS_PLAYING;
                                            sendMusicPlayBroadcast();
                                        }

                                    }
                                });
                            }else {
                                mMediaPlayer.prepare();
                                mPlayState = MPS_PREPARE;

                            }


                            mMediaPlayer.setOnErrorListener((mp, what, extra) -> {
                                if (mPlayState == MPS_INVALID || mPlayState == MPS_NO_FILE) return true;
                                Log.e("MusicControl", "播放失败：" + what + " extra=" + extra);
                                mPlayState = MPS_INVALID;
                                sendMusicPlayBroadcast();
                                return true;
                            });
                        } catch (Exception e) {
                           Log.e("MusicControl", "Cannot prepare track", e);
                           mPlayState = MPS_INVALID;
                           sendMusicPlayBroadcast();
                           return false;
                        }

//                    }
//                });



            } catch (Exception e) {
                mPlayState = MPS_INVALID;
                sendMusicPlayBroadcast();
                return false;
            }
        } else {
        }
        mCurMusic = mPlaylist.get(mCurPlayIndex);

        sendMusicPlayBroadcast();
        return true;
    }
    /**
     * 根据歌曲的id来播放。
     *
     * @param id
     * @return
     */

    public boolean playById(int id) {
        int position = seekPosById(mPlaylist, id);
        return position >= 0 && requestFocus() && prepare(position) && replay();
    }

    /**
     * 根据URL播放歌曲。
     *
     * @param music
     * @param url
     */
    public void playByUrl(Music music, String url) {
        if (requestFocus()) {
            try {
//                mMediaPlayer.setAudioCachePath(music.data);
//                mMediaPlayer.setOnCachedProgressUpdateListener(new MediaPlayerProxy.OnCachedProgressUpdateListener() {
//                    @Override
//                    public void updateCachedProgress(int progress) {
//                        mPendingProgress = progress;
//                    }
//                });
//                String localProxyUrl = mMediaPlayer.getLocalURLAndSetRemoteSocketAddress(url);
//                mPlaylist.add(mCurPlayIndex, music);    //插入到当前播放位置
//                mCurMusic = music;
//                mMediaPlayer.startProxy();
                resetPlayer();
//                mMediaPlayer.setDataSource(localProxyUrl);
                mMediaPlayer.prepareAsync();
                mMediaPlayer.start();
                mPlayState = MPS_PLAYING;
//                sendMusicPlayBroadcast();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 根据本地文件路径播放歌曲。
     *
     * @param path
     */
    public void play(String path) {
        if (requestFocus()) {
            try {
                resetPlayer();
                mMediaPlayer.setDataSource(path);
                mMediaPlayer.prepare();
                mMediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                    @Override
                    public void onPrepared(MediaPlayer mp) {
                        mMediaPlayer.start();
                        sendMusicPlayBroadcast();
                    }
                });
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void resetPlayer() {
        // MediaPlayer.reset() retains listeners from the previous source.
        mMediaPlayer.setOnPreparedListener(null);
        mMediaPlayer.setOnBufferingUpdateListener(null);
        mMediaPlayer.setOnErrorListener(null);
        mMediaPlayer.reset();
    }

    /**
     * 停止播放歌曲。
     */
    public void stop() {
        mPlayState = MPS_NO_FILE;
        resetPlayer();
        mAudioManager.abandonAudioFocus(audioFocusListener);
        mCurPlayIndex = -1;
        mCurMusic = null;
        sendMusicPlayBroadcast();
    }

    AudioManager.OnAudioFocusChangeListener audioFocusListener = new AudioManager.OnAudioFocusChangeListener() {
        public void onAudioFocusChange(int focusChange) {
            if (focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                mContext.sendBroadcast(new Intent().setClassName(mContext,
                                "com.extraordinary.weaves.tendency.notification.localpush.PlaybackBridgeReceiver")
                        .putExtra("playback_audio_focus_lost", true));
                // Pause playback
                pause();
            } else if (focusChange == AudioManager.AUDIOFOCUS_GAIN) {
                // Resume playback
                replay();
            } else if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
                mAudioManager.abandonAudioFocus(audioFocusListener);
                pause();
            }
        }
    };

    /**
     * 请求音频焦点。
     *
     * @return
     */
    private boolean requestFocus() {
        // Request audio focus for playback
        int result = mAudioManager.requestAudioFocus(audioFocusListener,
                // Use the music stream.
                AudioManager.STREAM_MUSIC,
                // Request permanent focus.
                AudioManager.AUDIOFOCUS_GAIN);
        return result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    /**
     * 根据位置播放列表中的歌曲。
     *
     * @param pos
     * @return
     */
    public boolean play(int pos) {
        if (pos < 0 || pos >= mPlaylist.size()) return false;
        if (requestFocus()) {
            if (mCurPlayIndex == pos && mPlayState != MPS_INVALID) {
                if (!mMediaPlayer.isPlaying()) {
                    mMediaPlayer.start();
                    mPlayState = MPS_PLAYING;
                    sendMusicPlayBroadcast();
                    mCurMusic = mPlaylist.get(mCurPlayIndex);
                    saveLatest(mCurMusic);
                } else {
                    pause();
                }
                return true;
            }
            if (!prepare(pos)) {
                return false;
            }
            return replay();
        } else {
            return false;
        }
    }

    /**
     * 获取当前播放歌曲的索引。
     *
     * @return
     */
    public int getCurPlayIndex() {
        return mCurPlayIndex;
    }

    /**
     * 保证索引在播放列表索引范围内。
     *
     * @param index
     * @return
     */
    private int reviseIndex(int index) {
        if (index < 0) {
            index = mPlaylist.size() - 1;
        }
        if (index >= mPlaylist.size()) {
            index = 0;
        }
        return index;
    }

    /**
     * 获取当前歌曲播放的位置。
     *
     * @return
     */
    public int position() {
        if (mPlayState == MPS_PLAYING || mPlayState == MPS_PAUSE) {
            return mMediaPlayer.getCurrentPosition();
        }
        return 0;
    }

    /**
     * 获取当前歌曲的时长。
     *
     * @return 毫秒
     */
    public int duration() {
//        if (mPlayState == MPS_PLAYING || mPlayState == MPS_PAUSE || mPlayState == MPS_PREPARE) {
//            return mMediaPlayer.getDuration();
//        }
        return 0;
//        if (mPlayState == MPS_INVALID || mPlayState == MPS_NO_FILE) {
//            return 0;
//        }
//        return mMediaPlayer.getDuration();
    }

    /**
     * 跳到指定进度播放歌曲。
     *
     * @param progress
     * @return
     */
    public boolean seekTo(int progress) {
        if (mPlayState == MPS_INVALID || mPlayState == MPS_NO_FILE) {
            return false;
        }
        int pro = reviseSeekValue(progress);
        int time = mMediaPlayer.getDuration();
        int curTime = (int) ((float) pro / 100 * time);
        mMediaPlayer.seekTo(curTime);
        return true;
    }

    /**
     * 获取歌曲的播放模式。
     *
     * @return
     */
    public int getPlayMode() {
        return mPlayMode;
    }

    /**
     * 设置歌曲的播放模式。
     *
     * @param mode
     */
    public void setPlayMode(int mode) {
        this.mPlayMode = mode;
    }

    /**
     * 清空播放列表。
     */
    public void clear() {
        stop();
    }

    /**
     * 在线缓冲进度。
     *
     * @return
     */
    public int pendingProgress() {
        return mPendingProgress;
    }

    public interface OnConnectCompletionListener {

        void onConnectCompletion(IMediaService service);
    }

    /**
     * 获取当前正在播放的歌曲。
     *
     * @return
     */
    public Music getCurMusic() {
        return mCurMusic;
    }

    /**
     * 检测当前歌曲是否正在播放中。
     *
     * @return
     */
    public boolean isPlaying() {
        return mPlaying;
    }

    /**
     * 暂停当前歌曲的播放。
     *
     * @return
     */
    public boolean pause() {
        if (mPlayState != MPS_PLAYING || mCurPlayIndex < 0 || mCurPlayIndex >= mPlaylist.size()) {
            return false;
        }
        mMediaPlayer.pause();
        mPlayState = MPS_PAUSE;
        mCurMusic = mPlaylist.get(mCurPlayIndex);
        sendMusicPlayBroadcast();
        return true;
    }

    /**
     * 播放上一首。
     *
     * @return
     */
    public boolean prev() {
        switch (mPlayMode) {
            case AppConfig.MPM_LIST_LOOP_PLAY:    //列表循环
                return moveLeft();
            case AppConfig.MPM_ORDER_PLAY:    //顺序播放
                if (mCurPlayIndex != 0) {
                    return moveLeft();
                } else {
                    return prepare(mCurPlayIndex);
                }
            case AppConfig.MPM_RANDOM_PLAY:   //随机播放
                int index = getRandomIndex();
                if (index != -1) {
                    mCurPlayIndex = index;
                } else {
                    mCurPlayIndex = 0;
                }
                if (prepare(mCurPlayIndex)) {
                    return replay();
                }
                return false;
            case AppConfig.MPM_SINGLE_LOOP_PLAY:  //单曲循环
                prepare(mCurPlayIndex);
                return replay();
                default:
                    return false;
        }
    }

    /**
     * 播放下一首。
     *
     * @return
     */
    public boolean next() {
        LiveEventBus.get(REFRESH_MUSIC_LOADING,Boolean.class).post(true);
        switch (mPlayMode) {
            case MPM_LIST_LOOP_PLAY:    //列表循环
                return moveRight();
            case MPM_ORDER_PLAY:    //顺序播放
                if (mCurPlayIndex != mPlaylist.size() - 1) {
                    return moveRight();
                } else {
                    return prepare(mCurPlayIndex);
                }
            case MPM_RANDOM_PLAY:   //随机播放
                int index = getRandomIndex();
                if (index != -1) {
                    mCurPlayIndex = index;
                } else {
                    mCurPlayIndex = 0;
                }
                if (prepare(mCurPlayIndex)) {
                    return replay();
                }
                return false;
            case MPM_SINGLE_LOOP_PLAY:  //单曲循环
                prepare(mCurPlayIndex);
                return replay();
                default:
                return false;
        }
    }

    @Override
    public void onCompletion(MediaPlayer mp) {
        next();
    }

    /**
     * 随机播放模式下获取播放索引。
     *
     * @return
     */
    private int getRandomIndex() {
        int size = mPlaylist.size();
        if (size == 0) {
            return -1;
        }
        return Math.abs(mRandom.nextInt() % size);
    }

    /**
     * 修正缓冲播放的进度在合理的范围内。
     *
     * @param progress
     * @return
     */
    private int reviseSeekValue(int progress) {
        if (progress < 0) {
            progress = 0;
        } else if (progress > 100) {
            progress = 100;
        }
        return progress;
    }

    /**
     * 刷新播放列表的歌曲。
     *
     * @param playlist
     */
    public void refreshPlaylist(List<Music> playlist) {
        mPlaylist.clear();
        mPlaylist.addAll(playlist);
        if (mCurMusic != null) {
            mCurPlayIndex = seekPosById(mPlaylist, mCurMusic.songId);
            if (mCurPlayIndex < 0) stop();
        }
    }

    /**
     * 在当前播放模式下播放上一首。
     *
     * @return
     */
    public boolean moveLeft() {
        if (mPlayState == MPS_NO_FILE) {
            return false;
        }
        mCurPlayIndex--;
        mCurPlayIndex = reviseIndex(mCurPlayIndex);
        if (!prepare(mCurPlayIndex)) {
            return false;
        }
        return replay();
    }

    /**
     * 在当前播放模式下播放下一首。
     *
     * @return
     */
    public boolean moveRight() {
        if (mPlayState == MPS_NO_FILE) {
            return false;
        }
        mCurPlayIndex++;
        mCurPlayIndex = reviseIndex(mCurPlayIndex);
        if (!prepare(mCurPlayIndex)) {
            return false;
        }
        return replay();
    }

    /**
     * 重头开始播放当前歌曲。
     *
     * @return
     */
    public boolean replay() {

        if (requestFocus()) {
            if (mPlayState == MPS_INVALID || mPlayState == MPS_NO_FILE) {
//                if (mPlaylist.get(mCurPlayIndex).data.contains("http")){
//
//                }else {
                    return false;
//                }
            }
            try{
                if (mPlaylist.get(mCurPlayIndex).data.contains("http")){
                    if (mPlayState == MPS_PAUSE ){
                        mMediaPlayer.start();
                    }else {
                        mMediaPlayer.setOnPreparedListener(null);
                        mMediaPlayer.reset();
                        mMediaPlayer.setDataSource(mPlaylist.get(mCurPlayIndex).data);
                        mMediaPlayer.prepareAsync(); // 仅在 IDLE 状态调用
                        mMediaPlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                            @Override
                            public void onPrepared(MediaPlayer mediaPlayer) {
                                mPlayState = MPS_PLAYING;
                                mMediaPlayer.start();
                            }
                        });
                    }

                }else {
                    mMediaPlayer.start();
                }
            }catch (Exception e){
                Log.e("MusicControl", "Cannot start track", e);
                mPlayState = MPS_INVALID;
                sendMusicPlayBroadcast();
                return false;
            }

            mPlayState = MPS_PLAYING;
            sendMusicPlayBroadcast();
            mCurMusic = mPlaylist.get(mCurPlayIndex);
            saveLatest(mCurMusic);
            return true;
        } else {
            return false;
        }
    }

    /**
     * 发送音乐播放/暂停的广播。
     */
    private void sendMusicPlayBroadcast() {
        setPlaying(mPlayState);
        Runnable listener = playbackChanged;
        if (listener != null) listener.run();
        Intent intent = new Intent(ACTION_PLAY);
        intent.putExtra("play_state", mPlayState);
        mContext.sendBroadcast(intent);
        publishPlaybackBridgeSnapshot();
    }

    public void publishPlaybackBridgeSnapshot() {
        Music song = mCurMusic;
        if (mCurPlayIndex >= 0 && mCurPlayIndex < mPlaylist.size()) {
            song = mPlaylist.get(mCurPlayIndex);
        }
        long duration = 0L;
        long position = 0L;
        // getDuration() in Idle/Error posts another asynchronous error to our listener.
        if (mPlayState == MPS_PLAYING || mPlayState == MPS_PAUSE) {
            try {
                duration = Math.max(0, mMediaPlayer.getDuration());
                position = Math.max(0, mMediaPlayer.getCurrentPosition());
            } catch (IllegalStateException ignored) { }
        }
        mContext.sendBroadcast(new Intent().setClassName(mContext,
                        "com.extraordinary.weaves.tendency.notification.localpush.PlaybackBridgeReceiver")
                .putExtra("playback_has_song", song != null)
                .putExtra("playback_is_playing", mPlaying)
                .putExtra("playback_title", song == null ? "" : song.musicName)
                .putExtra("playback_artist", song == null ? "" : song.artist)
                .putExtra("playback_duration", duration)
                .putExtra("playback_position", position));
//        Apollo.emit(ApolloEvent.REFRESH_LOCAL_NUMS);
    }

    /**
     * 获取当前的播放状态。
     *
     * @return
     */
    public int getPlayState() {
        return mPlayState;
    }

    /**
     * 获取播放列表。
     *
     * @return
     */
    public List<Music> getPlaylist() {
        return mPlaylist;
    }

    /**
     * 退出媒体播放。
     */
    public void exit() {
        mMediaPlayer.release();
        mCurPlayIndex = -1;
        mPlaylist.clear();
    }

    /**
     * 根据歌曲的ID，寻找出歌曲在当前播放列表中的位置。
     *
     * @param playlist
     * @param id
     * @return
     */
    public int seekPosById(List<Music> playlist, int id) {
        if (id == -1) {
            return -1;
        }
        int result = -1;
        if (playlist != null) {
            for (int i = 0; i < playlist.size(); i++) {
                if (id == playlist.get(i).songId) {
                    result = i;
                    break;
                }
            }
        }
        return result;
    }
}
