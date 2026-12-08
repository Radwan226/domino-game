package com.mahmoud.dominogame;

import android.Manifest;
import android.content.SharedPreferences;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;

import java.util.*;
import java.util.UUID;

public class Main extends Activity {
    LinearLayout root;
    ScrollView scroll;
    SharedPreferences prefs;
    String myId, myName;
    int myColorIdx;
    final int[] C = {0xFFEF5350,0xFF66BB6A,0xFF42A5F5,0xFFFFEE58};

    List<String> ids = Arrays.asList("P1","P2","P3","P4");
    Map<String,String> names = new HashMap<>();
    Map<String,Boolean> ready = new HashMap<>();
    Map<String,List<int[]>> hands = new HashMap<>();
    List<int[]> yard = new ArrayList<>();
    List<int[]> board = new ArrayList<>();
    String turn = "";
    boolean started = false;
    int sel = -1;

    AudioRecord rec;
    AudioTrack play;
    boolean voiceOn = false;
    String voiceMode = "all";
    String voiceTarget = "";
    Handler h = new Handler(Looper.getMainLooper());
    TextView voiceStatus;

    @Override protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.RECORD_AUDIO,Manifest.permission.INTERNET},1);
        prefs = getSharedPreferences("d",MODE_PRIVATE);
        myId = prefs.getString("id",null);
        myName = prefs.getString("name",null);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(20,20,20,20);
        scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
        if(myId==null) showLogin();
        else { myColorIdx = new Random().nextInt(4); showLobby(); }
    }

    void clr(){ root.removeAllViews(); }

    void showLogin(){
        clr();
        TextView t = new TextView(this);
        t.setText("دومينو أربعة لاعبين");
        t.setTextSize(24);
        t.setGravity(Gravity.CENTER);
        root.addView(t);

        EditText et = new EditText(this);
        et.setHint("اسمك");
        et.setGravity(Gravity.CENTER);
        et.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(et);

        Button b = new Button(this);
        b.setText("تسجيل دخول");
        b.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(b);
        b.setOnClickListener(v->{
            String n = et.getText().toString().trim();
            if(n.isEmpty()) return;
            myId = UUID.randomUUID().toString().substring(0,8).toUpperCase();
            myName = n;
            prefs.edit().putString("id",myId).putString("name",myName).apply();
            myColorIdx = new Random().nextInt(4);
            showLobby();
        });

        TextView idTv = new TextView(this);
        idTv.setText("معرفك: " + (myId==null?"سيتم إنشاؤه":myId));
        idTv.setGravity(Gravity.CENTER);
        root.addView(idTv);
    }

    void showLobby(){
        clr();
        TextView t = new TextView(this);
        t.setText("غرفة الانتظار");
        t.setTextSize(20);
        t.setGravity(Gravity.CENTER);
        root.addView(t);

        for(int i=0;i<4;i++){
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER);

            TextView pid = new TextView(this);
            pid.setText(ids.get(i));
            pid.setWidth(100);
            pid.setGravity(Gravity.CENTER);

            EditText et = new EditText(this);
            et.setHint("اللاعب " + (i+1));
            et.setWidth(200);
            if(i==0){ et.setText(myName); et.setEnabled(false); }

            CheckBox cb = new CheckBox(this);
            cb.setText("جاهز");
            if(i==0) cb.setChecked(true);

            row.addView(pid);
            row.addView(et);
            row.addView(cb);
            root.addView(row);

            final int idx = i;
            et.addTextChangedListener(new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence c,int a,int b,int d){}
                public void onTextChanged(CharSequence c,int a,int b,int d){ names.put(ids.get(idx), c.toString()); }
                public void afterTextChanged(android.text.Editable e){}
            });
            cb.setOnCheckedChangeListener((bb,checked)->ready.put(ids.get(idx),checked));

            names.put(ids.get(i), et.getText().toString().trim());
            ready.put(ids.get(i), cb.isChecked());
        }

        Button start = new Button(this);
        start.setText("بدء اللعبة");
        start.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(start);
        start.setOnClickListener(v->startGame());

        Button vbtn = new Button(this);
        vbtn.setText("قناة صوتية");
        vbtn.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(vbtn);
        vbtn.setOnClickListener(v->toggleVoice());

        TextView info = new TextView(this);
        info.setText("معرفك: " + myId);
        info.setGravity(Gravity.CENTER);
        root.addView(info);
    }

    void startGame(){
        started = true;
        yard.clear();
        board.clear();
        hands.clear();
        for(int a=0;a<=6;a++) for(int b=a;b<=6;b++) yard.add(new int[]{a,b});
        Collections.shuffle(yard);
        for(String id:ids){
            List<int[]> hand = new ArrayList<>();
            for(int i=0;i<7;i++) hand.add(yard.remove(yard.size()-1));
            hands.put(id, hand);
        }
        turn = ids.get(0);
        showGame();
    }

    void showGame(){
        clr();

        TextView turnTv = new TextView(this);
        turnTv.setText("دور: " + names.get(turn) + " (" + turn + ")");
        turnTv.setTextSize(18);
        turnTv.setGravity(Gravity.CENTER);
        root.addView(turnTv);

        LinearLayout boardArea = new LinearLayout(this);
        boardArea.setOrientation(LinearLayout.VERTICAL);
        boardArea.setGravity(Gravity.CENTER);
        TextView boardLabel = new TextView(this);
        boardLabel.setText("اللوح");
        boardLabel.setGravity(Gravity.CENTER);
        boardArea.addView(boardLabel);
        LinearLayout tilesRow = new LinearLayout(this);
        tilesRow.setOrientation(LinearLayout.HORIZONTAL);
        tilesRow.setGravity(Gravity.CENTER);
        for(int[] t:board) addTileView(tilesRow, t, false);
        boardArea.addView(tilesRow);
        root.addView(boardArea);

        TextView handLabel = new TextView(this);
        handLabel.setText("أوراقك");
        handLabel.setGravity(Gravity.CENTER);
        root.addView(handLabel);

        HorizontalScrollView hsv = new HorizontalScrollView(this);
        LinearLayout handRow = new LinearLayout(this);
        handRow.setOrientation(LinearLayout.HORIZONTAL);
        handRow.setGravity(Gravity.CENTER);
        List<int[]> myHand = hands.get(myId);
        for(int i=0;i<myHand.size();i++){
            final int idx = i;
            View tile = addTileView(handRow, myHand.get(i), true);
            tile.setOnClickListener(v->{
                if(!turn.equals(myId)) return;
                sel = idx;
                attemptPlay();
            });
        }
        hsv.addView(handRow);
        root.addView(hsv);

        LinearLayout ctrl = new LinearLayout(this);
        ctrl.setOrientation(LinearLayout.HORIZONTAL);
        ctrl.setGravity(Gravity.CENTER);

        Button draw = new Button(this);
        draw.setText("سحب");
        ctrl.addView(draw);
        draw.setOnClickListener(v->{
            if(!turn.equals(myId)) return;
            if(!yard.isEmpty()){
                hands.get(myId).add(yard.remove(yard.size()-1));
                showGame();
            }
        });

        Button pass = new Button(this);
        pass.setText("تخطي");
        ctrl.addView(pass);
        pass.setOnClickListener(v->{
            if(!turn.equals(myId)) return;
            nextTurn();
        });

        Button vbtn = new Button(this);
        vbtn.setText(voiceOn ? "إيقاف الصوت" : "تشغيل الصوت");
        ctrl.addView(vbtn);
        vbtn.setOnClickListener(v->toggleVoice());

        root.addView(ctrl);

        LinearLayout vt = new LinearLayout(this);
        vt.setOrientation(LinearLayout.HORIZONTAL);
        vt.setGravity(Gravity.CENTER);
        TextView vtLabel = new TextView(this);
        vtLabel.setText("هدف الصوت: ");
        vt.addView(vtLabel);
        Spinner sp = new Spinner(this);
        List<String> targets = new ArrayList<>();
        targets.add("الجميع");
        for(String id:ids) if(!id.equals(myId)) targets.add(names.get(id) + " (" + id + ")");
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, targets);
        sp.setAdapter(ad);
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> p, View q, int pos, long r){
                if(pos==0){ voiceMode="all"; voiceTarget=""; }
                else { voiceMode="private"; voiceTarget = ids.get(targets.indexOf(targets.get(pos)) - 1); }
            }
            public void onNothingSelected(AdapterView<?> p){}
        });
        vt.addView(sp);
        root.addView(vt);

        voiceStatus = new TextView(this);
        voiceStatus.setText("الصوت: " + (voiceOn ? "مفعل" : "موقف"));
        voiceStatus.setGravity(Gravity.CENTER);
        root.addView(voiceStatus);

        if(!turn.equals(myId)){
            h.postDelayed(this::botPlay, 1500);
        }
    }

    View addTileView(LinearLayout parent, int[] tile, boolean clickable){
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(8,8,8,8);
        tile.setBackgroundColor(clickable ? 0xFFBBDEFB : 0xFFCFD8DC);
        tile.setLayoutParams(new ViewGroup.LayoutParams(100, 120));
        TextView a = new TextView(this);
        a.setText(String.valueOf(tile[0]));
        a.setTextSize(20);
        a.setGravity(Gravity.CENTER);
        TextView b = new TextView(this);
        b.setText(String.valueOf(tile[1]));
        b.setTextSize(20);
        b.setGravity(Gravity.CENTER);
        tile.addView(a);
        tile.addView(b);
        parent.addView(tile);
        return tile;
    }

    void attemptPlay(){
        int[] tile = hands.get(myId).get(sel);
        int l = board.isEmpty() ? -1 : board.get(0)[0];
        int r = board.isEmpty() ? -1 : board.get(board.size()-1)[1];
        boolean placed = false;
        if(board.isEmpty()){
            board.add(tile);
            placed = true;
        } else if(tile[0] == l){
            int[] f = new int[]{tile[1], tile[0]};
            board.add(0, f);
            placed = true;
        } else if(tile[1] == l){
            board.add(0, tile);
            placed = true;
        } else if(tile[1] == r){
            board.add(tile);
            placed = true;
        } else if(tile[0] == r){
            int[] f = new int[]{tile[1], tile[0]};
            board.add(f);
            placed = true;
        }
        if(placed){
            hands.get(myId).remove(sel);
            sel = -1;
            if(hands.get(myId).isEmpty()){ endGame(myId); return; }
            nextTurn();
        } else {
            Toast.makeText(this, "لا يمكن اللعب بهذه الورقة", Toast.LENGTH_SHORT).show();
        }
    }

    void nextTurn(){
        int cur = ids.indexOf(turn);
        int next = (cur + 1) % 4;
        turn = ids.get(next);
        showGame();
    }

    void botPlay(){
        if(turn.equals(myId) || !started) return;
        String id = turn;
        List<int[]> hand = hands.get(id);
        boolean played = false;
        int l = board.isEmpty() ? -1 : board.get(0)[0];
        int r = board.isEmpty() ? -1 : board.get(board.size()-1)[1];
        for(int i=0;i<hand.size();i++){
            int[] t = hand.get(i);
            if(board.isEmpty()){
                board.add(t);
                hand.remove(i);
                played = true;
                break;
            }
            if(t[0] == l){
                int[] f = new int[]{t[1], t[0]};
                board.add(0, f);
                hand.remove(i);
                played = true;
                break;
            }
            if(t[1] == l){
                board.add(0, t);
                hand.remove(i);
                played = true;
                break;
            }
            if(t[1] == r){
                board.add(t);
                hand.remove(i);
                played = true;
                break;
            }
            if(t[0] == r){
                int[] f = new int[]{t[1], t[0]};
                board.add(f);
                hand.remove(i);
                played = true;
                break;
            }
        }
        if(!played && !yard.isEmpty()){
            hand.add(yard.remove(yard.size()-1));
        }
        if(hand.isEmpty()){ endGame(id); return; }
        nextTurn();
    }

    void endGame(String id){
        started = false;
        clr();
        TextView t = new TextView(this);
        t.setText("انتهت اللعبة! الفائز: " + names.get(id));
        t.setTextSize(22);
        t.setGravity(Gravity.CENTER);
        root.addView(t);
        Button b = new Button(this);
        b.setText("العودة للغرفة");
        b.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(b);
        b.setOnClickListener(v->showLobby());
    }

    void toggleVoice(){
        if(!voiceOn) startVoice();
        else stopVoice();
    }

    void startVoice(){
        voiceOn = true;
        int rate = 8000;
        int channelConfig = AudioFormat.CHANNEL_IN_MONO;
        int audioFormat = AudioFormat.ENCODING_PCM_16BIT;
        int bufSize = AudioRecord.getMinBufferSize(rate, channelConfig, audioFormat);
        rec = new AudioRecord(MediaRecorder.AudioSource.MIC, rate, channelConfig, audioFormat, bufSize);
        play = new AudioTrack(AudioManager.STREAM_MUSIC, rate, AudioFormat.CHANNEL_OUT_MONO, audioFormat, bufSize, AudioTrack.MODE_STREAM);
        rec.startRecording();
        play.play();
        new Thread(() -> {
            short[] data = new short[bufSize/2];
            while(voiceOn){
                int r = rec.read(data, 0, data.length);
                if(r > 0){
                    play.write(data, 0, r);
                    h.post(() -> voiceStatus.setText("الصوت: نشط -> " + (voiceMode.equals("all") ? "الجميع" : voiceTarget)));
                }
            }
        }).start();
        Toast.makeText(this, "تم تفعيل الميكروفون", Toast.LENGTH_SHORT).show();
    }

    void stopVoice(){
        voiceOn = false;
        if(rec != null){ rec.stop(); rec.release(); rec = null; }
        if(play != null){ play.stop(); play.release(); play = null; }
        h.post(() -> voiceStatus.setText("الصوت: موقوف"));
        Toast.makeText(this, "تم إيقاف الصوت", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy(){
        super.onDestroy();
        stopVoice();
    }
}