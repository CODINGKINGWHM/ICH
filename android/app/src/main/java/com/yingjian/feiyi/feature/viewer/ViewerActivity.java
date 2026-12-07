package com.yingjian.feiyi.feature.viewer;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import com.yingjian.feiyi.R;

public final class ViewerActivity extends Activity {
    public static final String EXTRA_ASSET_ID="com.yingjian.feiyi.viewer.ASSET_ID";

    public static boolean isSupported(Context context) {
        ActivityManager manager=context.getSystemService(ActivityManager.class);
        return manager!=null && manager.getDeviceConfigurationInfo().reqGlEsVersion>=0x00030000;
    }
    private static final int PAGE=0xff0b131b, PANEL=0xff101e2b;
    private static final int CREAM=0xfff2f3ef, MUTED=0xffa5bdcf, BLUE=0xffc6e3f6;
    private static final int EDGE=0xff344e63;
    private static final int WARM_PAGE=0xff17100f, WARM_PANEL=0xff211818;
    private static final int WARM_EDGE=0xff604036, GOLD=0xfff2c39a, TAN=0xffccb2a4;
    private static final int SHADOW_PAGE=0xff171216, SHADOW_PANEL=0xff241b20;
    private static final int SHADOW_EDGE=0xff60464c, AMBER=0xfff3ca91, PARCHMENT=0xffd3bdb0;
    private static final int QIN_PAGE=0xff0b1514, QIN_PANEL=0xff13231f;
    private static final int QIN_EDGE=0xff496053, JADE=0xffdce7c2, SAGE=0xffaabfb1;
    private static final String MUSEUM="https://3d.si.edu/object/3d/d8c6393a-4ebc-11ea-b77f-2e728ce88125";
    private static final String MODEL="https://www.innerscene.com/tools/library/3d-parts/chinese-baluster-vase-c9f56893";
    private static final String LACQUER_MUSEUM="https://muzea.malopolska.pl/en/objects-list/2773";
    private static final String LACQUER_MODEL="https://zenodo.org/records/21567599";
    private static final String LACQUER_CRAFT="https://www.ihchina.cn/project_details/14357.html";
    private static final String PUPPET_MUSEUM="https://www.metmuseum.org/art/collection/search/60988";
    private static final String PUPPET_CRAFT="https://ich.unesco.org/en/RL/chinese-shadow-puppetry-00421";
    private static final String GUQIN_MUSEUM="https://www.metmuseum.org/art/collection/search/503523";
    private static final String GUQIN_CRAFT="https://ich.unesco.org/en/RL/guqin-and-its-music-00061";

    private final TextView[] angleOptions=new TextView[3];
    private static final PatternRegion[] REGIONS=PatternRegion.values();
    private final TextView[] patternOptions=new TextView[REGIONS.length];
    private final TextView[] exhibitOptions=new TextView[Exhibit.values().length];
    private final TextView[] lacquerOptions=new TextView[2], craftOptions=new TextView[3];
    private final TextView[] puppetOptions=new TextView[2];
    private final TextView[] puppetViews=new TextView[3];
    private final TextView[] puppetParts=new TextView[8];
    private final TextView[] puppetLayers=new TextView[4];
    private final TextView[] guqinOptions=new TextView[GuqinAngle.values().length];
    private final TextView[] audioOptions=new TextView[GuqinAudio.Clip.values().length];
    private final TextView[] enamelOptions=new TextView[EnamelViewpoint.values().length];
    private final ScanView.Camera[] angles={ScanView.FRONT,ScanView.MOUTH,ScanView.BASE};
    private final String[] anglesText={"瓶身","瓶口","底足"};
    private final String[] titles={"瓶身 · 庭院人物纹","瓶口 · 口沿与内壁","底足 · 圈足与底款"};
    private final String[] details={
            "绕瓶身转动，庭院里的乐舞人物会依次出现。颈部还能看到一圈花枝纹。",
            "从上方观察口沿和近口的内壁。瓶腹深处超出这份扫描的记录范围。",
            "底面可见青花叶纹、圈足的磨痕和馆方写在底面的编号。"
    };
    private final String[] craftTitles={"制胎","髹漆","雕刻"};
    private final String[] craftDescriptions={
            "先做出器物的胎体，定下盒盖与盒身的形状。",
            "在胎体上反复涂漆，逐层积累到可以雕刻的厚度。",
            "在漆层上刻出深浅不同的沟槽，留下凸起的龙纹与云纹。"
    };
    private enum LacquerMode { OVERVIEW, LIGHT, CRAFT }
    private enum PuppetMode { MODEL, PARTS, LAYERS, STAGE }

    private Exhibit exhibit=Exhibit.PORCELAIN;
    private LacquerMode lacquerMode=LacquerMode.OVERVIEW;
    private PuppetMode puppetMode=PuppetMode.MODEL;
    private PuppetPart puppetPart;
    private ScanView viewer;
    private PuppetStageView puppetStage;
    private PuppetOverlay puppetOverlay;
    private GuqinHui guqinHui;
    private GuqinAudio guqinAudio;
    private TextView spin, patterns, light, craft, brand, provenance, headingTitle, headingCredit, gestures;
    private TextView joints, resetPose, splitPuppet, layersPuppet, openStage;
    private TextView listen;
    private TextView viewTitle, viewDetail, loading, cardLocation, cardTitle, cardCaption, lampDirection;
    private TextView puppetSourceNote;
    private LinearLayout page, panel, patternCard, angleRow, patternRow, lacquerRow, craftRow, lampRow;
    private LinearLayout puppetRow, puppetViewRow, puppetPartRowTop, puppetPartRowBottom, puppetLayerRow;
    private LinearLayout guqinRow;
    private LinearLayout audioPanel;
    private boolean audioOpen;
    private LinearLayout enamelRow;
    private TextView enamelCraft;
    private EnamelViewpoint enamelViewpoint;
    private SeekBar lamp;
    private LacquerLayersView layers;
    private ImageView patternPhoto;
    private Bitmap[] patternDetails;
    private PatternRegion selectedPattern=PatternRegion.COURTYARD;
    private boolean spinning, patternOpen, puppetJoints, backstage;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        View decor=getWindow().getDecorView();
        decor.setSystemUiVisibility(decor.getSystemUiVisibility()
                & ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        page=column();

        LinearLayout heading=column();
        heading.setPadding(dp(21),dp(7),dp(19),dp(8));
        LinearLayout headline=row();
        TextView back=control("‹",26);
        back.setContentDescription(getText(R.string.viewer_return));
        back.setOnClickListener(view -> finish());
        headline.addView(back,new LinearLayout.LayoutParams(dp(44),dp(44)));
        brand=text("遗境智游  /  互动展馆",13,BLUE);
        brand.setLetterSpacing(.075f);
        headline.addView(brand,new LinearLayout.LayoutParams(0,-2,1f));
        provenance=control("展品资料",12);
        provenance.setPadding(dp(10),0,dp(10),0);
        provenance.setOnClickListener(view -> showProvenance());
        headline.addView(provenance,new LinearLayout.LayoutParams(-2,dp(41)));
        heading.addView(headline);
        GallerySelector selector=new GallerySelector(this,this::swipeExhibit);
        selector.setPadding(0,dp(6),0,dp(10));
        for(Exhibit item : Exhibit.values()) {
            int index=item.ordinal();
            TextView option=control(item.label,13);
            option.setOnClickListener(view -> selectExhibit(item));
            exhibitOptions[index]=option;
            addOption(selector,option,index,exhibitOptions.length);
        }
        heading.addView(selector);
        headingTitle=text("",29,CREAM);
        headingTitle.setTypeface(Typeface.create("serif",Typeface.BOLD));
        heading.addView(headingTitle);
        headingCredit=text("",13,MUTED);
        heading.addView(headingCredit);
        page.addView(heading);

        FrameLayout stage=new FrameLayout(this);
        viewer=new ScanView(this,this::onModelReady,this::onLoadFailed,() -> setSpin(false));
        stage.addView(viewer,new FrameLayout.LayoutParams(-1,-1));
        puppetStage=new PuppetStageView(this);
        puppetStage.setVisibility(View.GONE);
        stage.addView(puppetStage,new FrameLayout.LayoutParams(-1,-1));
        puppetOverlay=new PuppetOverlay(this,viewer::puppetMarkers,this::selectPuppetPart);
        puppetOverlay.setVisibility(View.GONE);
        viewer.onPuppetFrame(puppetOverlay::postInvalidateOnAnimation);
        stage.addView(puppetOverlay,new FrameLayout.LayoutParams(-1,-1));
        guqinHui=new GuqinHui(this,viewer::guqinHuiPoints,this::selectGuqinHui);
        guqinHui.setVisibility(View.GONE);
        viewer.onGuqinFrame(guqinHui::postInvalidateOnAnimation);
        stage.addView(guqinHui,new FrameLayout.LayoutParams(-1,-1));
        loading=text("正在载入馆藏扫描…",14,MUTED);
        loading.setGravity(Gravity.CENTER);
        stage.addView(loading,new FrameLayout.LayoutParams(-1,-1));
        puppetSourceNote=text("正面实拍 · 背面示意",11,PARCHMENT);
        puppetSourceNote.setPadding(dp(9),dp(5),dp(9),dp(5));
        puppetSourceNote.setBackground(outline(SHADOW_PANEL,SHADOW_EDGE,8));
        FrameLayout.LayoutParams noteSize=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.END);
        noteSize.setMargins(0,dp(8),dp(19),0);
        stage.addView(puppetSourceNote,noteSize);
        patternCard=createPatternCard();
        FrameLayout.LayoutParams cardSize=new FrameLayout.LayoutParams(dp(142),-2,Gravity.END|Gravity.CENTER_VERTICAL);
        cardSize.setMarginEnd(dp(12));
        stage.addView(patternCard,cardSize);
        page.addView(stage,new LinearLayout.LayoutParams(-1,0,1f));

        LinearLayout interaction=row();
        interaction.setPadding(dp(19),0,dp(18),0);
        gestures=text("单指旋转 · 双指缩放",12,MUTED);
        interaction.addView(gestures,new LinearLayout.LayoutParams(0,-2,1f));
        patterns=interactionButton(interaction,"看纹样",() -> {
            if(patternOpen) closePattern(); else openPattern();
        });
        light=interactionButton(interaction,"看刀工",() ->
                showLacquerMode(lacquerMode==LacquerMode.LIGHT ? LacquerMode.OVERVIEW : LacquerMode.LIGHT));
        craft=interactionButton(interaction,"看工艺",() ->
                showLacquerMode(lacquerMode==LacquerMode.CRAFT ? LacquerMode.OVERVIEW : LacquerMode.CRAFT));
        joints=interactionButton(interaction,"看关节",() -> {
            puppetJoints=!puppetJoints;
            puppetStage.showJoints(puppetJoints);
            updatePuppetPanel();
        });
        resetPose=interactionButton(interaction,"重置姿势",puppetStage::resetPose);
        splitPuppet=interactionButton(interaction,"拆构件",() ->
                showPuppetMode(puppetMode==PuppetMode.PARTS ? PuppetMode.MODEL : PuppetMode.PARTS));
        layersPuppet=interactionButton(interaction,"看纹样",() ->
                showPuppetMode(puppetMode==PuppetMode.LAYERS ? PuppetMode.MODEL : PuppetMode.LAYERS));
        openStage=interactionButton(interaction,"去操纵",() ->
                showPuppetMode(puppetMode==PuppetMode.STAGE ? PuppetMode.MODEL : PuppetMode.STAGE));
        listen=interactionButton(interaction,"听琴",() -> setGuqinAudioOpen(!audioOpen));
        enamelCraft=interactionButton(interaction,"看掐丝工艺",this::showEnamelCraft);
        spin=control("自动旋转",12);
        spin.setPadding(dp(10),0,dp(10),0);
        spin.setOnClickListener(view -> {
            viewer.stopTransition();
            setSpin(!spinning);
        });
        interaction.addView(spin,new LinearLayout.LayoutParams(-2,dp(41)));
        LinearLayout.LayoutParams interactionSize=new LinearLayout.LayoutParams(-1,dp(53));
        interactionSize.bottomMargin=dp(3);
        page.addView(interaction,interactionSize);

        panel=column();
        panel.setPadding(dp(16),dp(11),dp(16),dp(13));
        buildEnamelControls();
        angleRow=row();
        for(int i=0;i<angleOptions.length;i++) {
            final int index=i;
            TextView chip=control(anglesText[i],14);
            chip.setOnClickListener(view -> applyAngle(index,true));
            angleOptions[i]=chip;
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(45),1);
            size.setMarginEnd(i==angleOptions.length-1 ? 0 : dp(8));
            angleRow.addView(chip,size);
        }
        panel.addView(angleRow);
        patternRow=row();
        for(PatternRegion region : REGIONS) {
            int index=region.ordinal();
            TextView chip=control(region.label,12);
            chip.setOnClickListener(view -> showPattern(region));
            patternOptions[index]=chip;
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(45),1);
            size.setMarginEnd(index==REGIONS.length-1 ? 0 : dp(6));
            patternRow.addView(chip,size);
        }
        panel.addView(patternRow);
        lacquerRow=row();
        for(int i=0;i<lacquerOptions.length;i++) {
            int index=i;
            TextView option=control(i==0 ? "盒盖" : "盒侧",14);
            option.setOnClickListener(view -> showLacquerAngle(index,true));
            lacquerOptions[i]=option;
            addOption(lacquerRow,option,i,lacquerOptions.length);
        }
        panel.addView(lacquerRow);
        lampRow=row();
        lampDirection=text("",13,GOLD);
        lampDirection.setMinWidth(dp(92));
        lampRow.addView(lampDirection);
        lamp=new SeekBar(this);
        lamp.setContentDescription("侧光方向，从左到右");
        lamp.setMax(100);
        lamp.setProgress(18);
        lamp.setProgressTintList(ColorStateList.valueOf(GOLD));
        lamp.setThumbTintList(ColorStateList.valueOf(GOLD));
        lamp.setProgressBackgroundTintList(ColorStateList.valueOf(WARM_EDGE));
        lamp.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean fromUser) {
                updateLamp(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        lampRow.addView(lamp,new LinearLayout.LayoutParams(0,dp(45),1f));
        panel.addView(lampRow);
        craftRow=row();
        for(int i=0;i<craftOptions.length;i++) {
            int step=i;
            TextView option=control(craftTitles[i],14);
            option.setOnClickListener(view -> showCraftStep(step,true));
            craftOptions[i]=option;
            addOption(craftRow,option,i,craftOptions.length);
        }
        panel.addView(craftRow);
        puppetRow=row();
        for(int i=0;i<puppetOptions.length;i++) {
            final boolean behind=i==1;
            TextView option=control(behind ? "幕后操纵" : "幕前观影",14);
            option.setOnClickListener(view -> {
                backstage=behind;
                puppetStage.showBackstage(behind);
                updatePuppetPanel();
            });
            puppetOptions[i]=option;
            addOption(puppetRow,option,i,puppetOptions.length);
        }
        panel.addView(puppetRow);
        puppetViewRow=row();
        String[] labels={"正面","侧面","背面"};
        for(int i=0;i<labels.length;i++) {
            int angle=i;
            TextView choice=control(labels[i],14);
            choice.setOnClickListener(view -> showPuppetAngle(angle,true));
            puppetViews[i]=choice;
            addOption(puppetViewRow,choice,i,labels.length);
        }
        panel.addView(puppetViewRow);
        puppetPartRowTop=row();
        puppetPartRowBottom=row();
        puppetPartRowBottom.setPadding(0,dp(7),0,0);
        panel.addView(puppetPartRowTop);
        panel.addView(puppetPartRowBottom);
        addPuppetParts(puppetParts,new LinearLayout[]{puppetPartRowTop,puppetPartRowBottom},0);
        puppetLayerRow=row();
        panel.addView(puppetLayerRow);
        addPuppetParts(puppetLayers,new LinearLayout[]{puppetLayerRow},PuppetPart.OUTLINE.ordinal());
        guqinRow=row();
        for(GuqinAngle angle : GuqinAngle.values()) {
            TextView option=control(angle.label,14);
            option.setOnClickListener(view -> showGuqinAngle(angle,true));
            guqinOptions[angle.ordinal()]=option;
            addOption(guqinRow,option,angle.ordinal(),guqinOptions.length);
        }
        panel.addView(guqinRow);
        layers=new LacquerLayersView(this);
        LinearLayout.LayoutParams layerSize=new LinearLayout.LayoutParams(-1,dp(76));
        layerSize.topMargin=dp(8);
        panel.addView(layers,layerSize);
        viewTitle=text("",17,CREAM);
        viewTitle.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        viewTitle.setPadding(dp(2),dp(13),dp(2),0);
        panel.addView(viewTitle);
        viewDetail=text("",13,MUTED);
        viewDetail.setPadding(dp(2),dp(6),dp(2),0);
        viewDetail.setLineSpacing(dp(2),1);
        viewDetail.setMinHeight(dp(48));
        viewDetail.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        panel.addView(viewDetail);
        audioPanel=column();
        LinearLayout tracks=row();
        for(GuqinAudio.Clip clip : GuqinAudio.Clip.values()) {
            TextView option=control(clip.label,14);
            option.setOnClickListener(view -> guqinAudio.toggle(clip));
            audioOptions[clip.ordinal()]=option;
            addOption(tracks,option,clip.ordinal(),audioOptions.length);
        }
        audioPanel.addView(tracks);
        TextView soundCredit=control("示范录音 · Charlie Huang  ›",12);
        soundCredit.setTextColor(SAGE);
        soundCredit.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        soundCredit.setOnClickListener(view -> showAudioSources());
        audioPanel.addView(soundCredit,new LinearLayout.LayoutParams(-1,dp(42)));
        audioPanel.setVisibility(View.GONE);
        panel.addView(audioPanel);
        guqinAudio=new GuqinAudio(this,this::refreshAudioControls,() ->
                Toast.makeText(this,"暂时无法播放古琴录音",Toast.LENGTH_SHORT).show());
        page.addView(panel);
        setContentView(page);
        String assetId=saved==null ? getIntent().getStringExtra(EXTRA_ASSET_ID) : saved.getString(EXTRA_ASSET_ID);
        Exhibit start=Exhibit.fromAssetId(assetId);
        showExhibit(start);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString(EXTRA_ASSET_ID,exhibit.assetId);
    }

    private void addOption(LinearLayout container,TextView option,int index,int count) {
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(0,dp(42),1f);
        size.setMarginEnd(index==count-1 ? 0 : dp(8));
        container.addView(option,size);
    }

    private void addPuppetParts(TextView[] controls,LinearLayout[] rows,int firstPart) {
        PuppetPart[] parts=PuppetPart.values();
        for(int i=0;i<controls.length;i++) {
            PuppetPart part=i==0 ? null : parts[firstPart+i-1];
            TextView option=control(part==null ? "全览" : part.label,13);
            option.setOnClickListener(view -> selectPuppetPart(part));
            controls[i]=option;
            addOption(rows[i/4],option,i%4,4);
        }
    }

    private TextView interactionButton(LinearLayout container,String label,Runnable action) {
        TextView button=control(label,12);
        button.setPadding(dp(9),0,dp(9),0);
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(-2,dp(41));
        size.setMarginEnd(dp(6));
        container.addView(button,size);
        return button;
    }

    private void swipeExhibit(int direction) {
        int index=exhibit.ordinal()+direction;
        Exhibit[] exhibits=Exhibit.values();
        if(index>=0 && index<exhibits.length) selectExhibit(exhibits[index]);
    }

    private void selectExhibit(Exhibit target) {
        if(target!=exhibit) showExhibit(target);
    }

    private void showExhibit(Exhibit target) {
        setGuqinAudioOpen(false);
        setSpin(false);
        setPatternOpen(false);
        patternCard.animate().cancel();
        patternCard.setVisibility(View.GONE);
        exhibit=target;
        boolean lacquer=exhibit==Exhibit.LACQUER;
        boolean puppet=exhibit==Exhibit.PUPPET;
        boolean guqin=exhibit==Exhibit.GUQIN;
        boolean enamel=exhibit==Exhibit.ENAMEL;
        puppetMode=PuppetMode.MODEL;
        puppetPart=null;
        int background=guqin ? QIN_PAGE : puppet ? SHADOW_PAGE : lacquer ? WARM_PAGE : PAGE;
        int controls=controlFill(PANEL);
        int accent=accent(), secondary=guqin ? SAGE : puppet ? PARCHMENT : lacquer ? TAN : MUTED;
        page.setBackgroundColor(background);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(controls);
        panel.setBackgroundColor(controls);
        brand.setTextColor(accent);
        provenance.setTextColor(secondary);
        provenance.setBackground(outline(controls,edge(),10));
        headingTitle.setText(exhibit.title);
        headingCredit.setText(exhibit.credit);
        headingCredit.setTextColor(secondary);
        gestures.setTextColor(secondary);
        gestures.setText("单指旋转 · 双指缩放");
        loading.setTextColor(secondary);
        loading.setBackgroundColor(background);
        viewDetail.setTextColor(secondary);
        styleOptions(exhibitOptions,exhibit.ordinal());
        styleAction(patterns,true);
        styleAction(spin,false);
        styleAction(listen,true);
        patterns.setVisibility(exhibit==Exhibit.PORCELAIN ? View.VISIBLE : View.GONE);
        light.setVisibility(lacquer ? View.VISIBLE : View.GONE);
        craft.setVisibility(lacquer ? View.VISIBLE : View.GONE);
        spin.setVisibility(puppet ? View.GONE : View.VISIBLE);
        enamelCraft.setVisibility(enamel ? View.VISIBLE : View.GONE);
        styleAction(enamelCraft,true);
        guqinRow.setVisibility(guqin ? View.VISIBLE : View.GONE);
        listen.setVisibility(guqin ? View.VISIBLE : View.GONE);
        guqinHui.setVisibility(View.GONE);
        viewer.setGuqinHuiVisible(false);
        updatePuppetVisibility();
        loading.setOnClickListener(null);
        loading.setClickable(false);
        showLacquerMode(LacquerMode.OVERVIEW);
        loading.setText(puppet ? "正在载入皮影模型…" : "正在载入馆藏扫描…");
        loading.setVisibility(View.VISIBLE);
        setModelControlsEnabled(false);
        if(puppet) {
            viewer.showPuppet(false,false,null,false);
            showPuppetAngle(0,false);
            stylePuppetActions();
        }
        if(exhibit==Exhibit.PORCELAIN) applyAngle(0,false);
        if(guqin) showGuqinAngle(GuqinAngle.FACE,false);
        enamelRow.setVisibility(enamel ? View.VISIBLE : View.GONE);
        if(enamel) showEnamelView(EnamelViewpoint.WHOLE,false);
        viewer.selectExhibit(exhibit);
    }

    private void buildEnamelControls() {
        enamelRow=row();
        for(EnamelViewpoint point : EnamelViewpoint.values()) {
            TextView option=control(point.label,13);
            option.setOnClickListener(v -> showEnamelView(point,true));
            enamelOptions[point.ordinal()]=option;
            addOption(enamelRow,option,point.ordinal(),enamelOptions.length);
        }
        panel.addView(enamelRow);
    }

    private void showEnamelView(EnamelViewpoint point,boolean animate) {
        enamelViewpoint=point;
        setSpin(false);
        styleOptions(enamelOptions,point.ordinal());
        viewTitle.setText(point.title);
        viewDetail.setText(point.detail);
        viewer.setEnamelRegion(point.ordinal());
        if(animate) viewer.moveTo(point.camera);
    }

    private void showEnamelCraft() {
        new AlertDialog.Builder(this)
                .setTitle("铜胎掐丝珐琅")
                .setMessage("制胎和掐丝\n先做出铜胎，再将细铜丝弯成纹样，固定在胎体上。\n\n点蓝和烧制\n把珐琅釉填进铜丝围出的色区，通过烧制使釉料熔融。\n\n磨光和镀金\n磨平釉面，使铜丝纹路清楚显露，再处理露出的金属表面。")
                .setPositiveButton("非遗资料",(dialog,which) -> open("https://www.ihchina.cn/art/detail/id/14341.html"))
                .setNegativeButton("返回展品",null)
                .show();
    }

    private void showGuqinAngle(GuqinAngle angle,boolean animate) {
        setSpin(false);
        boolean showHui=angle==GuqinAngle.HUI;
        guqinHui.reset();
        guqinHui.setVisibility(showHui ? View.VISIBLE : View.GONE);
        viewer.setGuqinHuiVisible(showHui);
        styleOptions(guqinOptions,angle.ordinal());
        viewTitle.setText(angle.title);
        viewDetail.setText(angle.detail);
        if(animate) viewer.moveTo(angle.camera);
    }

    private void selectGuqinHui(int number) {
        viewTitle.setText("第 "+number+" 徽");
        viewDetail.setText(number==7 ? "七徽靠近弦长的中点。古琴的十三徽为沿弦取音提供参照。"
                : "琴徽从靠近琴首的一端数起。沿琴弦观察，可以看到相邻琴徽的间距怎样变化。");
    }

    private void setGuqinAudioOpen(boolean open) {
        audioOpen=open;
        if(!open) guqinAudio.stop();
        audioPanel.setVisibility(open ? View.VISIBLE : View.GONE);
        listen.setText(open ? "收起听琴" : "听琴");
        listen.setSelected(open);
        styleAction(listen,true);
        if(open) refreshAudioControls();
    }

    private void refreshAudioControls() {
        GuqinAudio.Clip active=guqinAudio.active();
        styleOptions(audioOptions,active==null ? -1 : active.ordinal());
        for(GuqinAudio.Clip clip : GuqinAudio.Clip.values()) {
            String label=clip.label;
            if(clip==active) label=guqinAudio.isPlaying() ? "停止 "+label : "取消加载";
            audioOptions[clip.ordinal()].setText(label);
        }
    }

    private void showAudioSources() {
        new AlertDialog.Builder(this)
                .setTitle("古琴示范录音")
                .setMessage("正调音阶与泛音示范均由 Charlie Huang 录制并释入公共领域。")
                .setPositiveButton("正调音阶来源",(dialog,which) -> open(GuqinAudio.Clip.STANDARD.source))
                .setNeutralButton("泛音示范来源",(dialog,which) -> open(GuqinAudio.Clip.HARMONICS.source))
                .setNegativeButton("关闭",null)
                .show();
    }

    private void showPuppetMode(PuppetMode mode) {
        boolean leavingStage=puppetMode==PuppetMode.STAGE;
        puppetMode=mode;
        puppetPart=null;
        updatePuppetVisibility();
        stylePuppetActions();
        if(mode==PuppetMode.STAGE) {
            viewer.stopTransition();
            updatePuppetPanel();
            loading.setText("正在载入影人…");
            loading.setVisibility(View.VISIBLE);
            setModelControlsEnabled(false);
            puppetStage.prepare(ready -> {
                if(isDestroyed() || exhibit!=Exhibit.PUPPET || puppetMode!=PuppetMode.STAGE) return;
                if(ready) {
                    setModelControlsEnabled(true);
                    loading.setVisibility(View.GONE);
                } else {
                    onLoadFailed(exhibit);
                }
            });
            return;
        }
        if(leavingStage) {
            viewer.selectExhibit(Exhibit.PUPPET);
            loading.setText("正在载入皮影模型…");
            loading.setVisibility(View.VISIBLE);
            setModelControlsEnabled(false);
        }
        if(mode==PuppetMode.MODEL) {
            viewer.showPuppet(false,false,null,true);
            showPuppetAngle(0,true);
        } else {
            selectPuppetPart(null);
        }
    }

    private void updatePuppetVisibility() {
        boolean puppet=exhibit==Exhibit.PUPPET;
        boolean stage=puppet && puppetMode==PuppetMode.STAGE;
        boolean parts=puppet && puppetMode==PuppetMode.PARTS;
        boolean layers=puppet && puppetMode==PuppetMode.LAYERS;
        boolean model=puppet && puppetMode==PuppetMode.MODEL;
        openStage.setVisibility(puppet ? View.VISIBLE : View.GONE);
        splitPuppet.setVisibility(puppet && !stage ? View.VISIBLE : View.GONE);
        layersPuppet.setVisibility(puppet && !stage ? View.VISIBLE : View.GONE);
        joints.setVisibility(stage ? View.VISIBLE : View.GONE);
        resetPose.setVisibility(stage ? View.VISIBLE : View.GONE);
        puppetRow.setVisibility(stage ? View.VISIBLE : View.GONE);
        puppetViewRow.setVisibility(model ? View.VISIBLE : View.GONE);
        puppetPartRowTop.setVisibility(parts ? View.VISIBLE : View.GONE);
        puppetPartRowBottom.setVisibility(parts ? View.VISIBLE : View.GONE);
        puppetLayerRow.setVisibility(layers ? View.VISIBLE : View.GONE);
        puppetStage.setVisibility(stage ? View.VISIBLE : View.GONE);
        puppetSourceNote.setVisibility(puppet && !stage ? View.VISIBLE : View.GONE);
        puppetOverlay.setVisibility((parts || layers) && puppetPart==null ? View.VISIBLE : View.GONE);
        gestures.setText(stage ? "拖动金色圆点" : puppet ? "滑动旋转" : "单指旋转 · 双指缩放");
        // Keep EGL alive when the opaque performance stage covers the model.
        viewer.setEnabled(!stage);
        viewer.setImportantForAccessibility(stage ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }

    private void stylePuppetActions() {
        boolean stage=puppetMode==PuppetMode.STAGE;
        boolean parts=puppetMode==PuppetMode.PARTS;
        boolean layers=puppetMode==PuppetMode.LAYERS;
        openStage.setText(stage ? "返回 3D" : "去操纵");
        splitPuppet.setText(parts ? "合拢" : "拆构件");
        layersPuppet.setText(layers ? "收起纹样" : "看纹样");
        styleAction(openStage,stage);
        styleAction(splitPuppet,!layers && !stage);
        styleAction(layersPuppet,layers);
        styleAction(resetPose,false);
    }

    private void showPuppetAngle(int angle,boolean animate) {
        styleOptions(puppetViews,angle);
        ScanView.Camera[] angles={ScanView.PUPPET_FRONT,ScanView.PUPPET_SIDE,ScanView.PUPPET_BACK};
        String[] titles={"正面 · 馆藏实拍纹理","侧面 · 薄片叠合示意","背面 · 结构示意"};
        String[] descriptions={
                "正面来自馆藏黑白照片。背面和厚度按可见构件做示意。",
                "从侧面观察皮片与关节的叠放。厚度为演示估算。",
                "用素色展示皮片和杆的连接示意。馆藏开放图记录了正面。"
        };
        viewTitle.setText(titles[angle]);
        viewDetail.setText(descriptions[angle]);
        if(animate) viewer.moveTo(angles[angle]);
    }

    private void selectPuppetPart(PuppetPart part) {
        puppetPart=part;
        boolean layers=puppetMode==PuppetMode.LAYERS;
        puppetOverlay.setVisibility(part==null ? View.VISIBLE : View.GONE);
        int first=layers ? PuppetPart.OUTLINE.ordinal() : 0;
        styleOptions(layers ? puppetLayers : puppetParts,part==null ? 0 : part.ordinal()-first+1);
        viewer.showPuppet(layers,true,part,true);
        viewer.moveTo(part!=null ? ScanView.PUPPET_DETAIL
                : layers ? ScanView.PUPPET_LAYERS : ScanView.PUPPET_EXPLODED);
        viewTitle.setText(part!=null ? part.label : layers ? "袖口纹样 · 分层示意" : "构件拆解 · 七个部件");
        viewDetail.setText(part!=null ? part.description : layers
                ? "依次看外轮廓、镂刻示意和馆藏照片中的表面纹样。"
                : "选择一个部件可单独放大。各层距离为观察演示。");
    }

    private void showLacquerMode(LacquerMode mode) {
        lacquerMode=mode;
        boolean lacquer=exhibit==Exhibit.LACQUER;
        boolean inspecting=lacquer && mode==LacquerMode.LIGHT;
        boolean explaining=lacquer && mode==LacquerMode.CRAFT;
        angleRow.setVisibility(exhibit==Exhibit.PORCELAIN && !patternOpen ? View.VISIBLE : View.GONE);
        patternRow.setVisibility(exhibit==Exhibit.PORCELAIN && patternOpen ? View.VISIBLE : View.GONE);
        lacquerRow.setVisibility(lacquer && mode==LacquerMode.OVERVIEW ? View.VISIBLE : View.GONE);
        lampRow.setVisibility(inspecting ? View.VISIBLE : View.GONE);
        craftRow.setVisibility(explaining ? View.VISIBLE : View.GONE);
        layers.setVisibility(explaining ? View.VISIBLE : View.GONE);
        light.setText(inspecting ? "收起刀工" : "看刀工");
        craft.setText(explaining ? "收起工艺" : "看工艺");
        light.setSelected(inspecting);
        craft.setSelected(explaining);
        styleAction(light,!explaining);
        styleAction(craft,explaining);
        viewer.setInspection(inspecting);
        if(!lacquer) return;
        setSpin(false);
        switch(mode) {
            case LIGHT:
                updateLamp(lamp.getProgress());
                viewTitle.setText("侧光下的雕刻");
                viewDetail.setText("移动灯光，观察龙纹的凸起和刀口的暗部如何变化。");
                viewer.moveTo(ScanView.LACQUER_DETAIL);
                break;
            case CRAFT:
                showCraftStep(0,false);
                viewer.moveTo(ScanView.LACQUER_FRONT);
                break;
            case OVERVIEW:
                showLacquerAngle(0,true);
                break;
        }
    }

    private void showLacquerAngle(int index,boolean animate) {
        setSpin(false);
        styleOptions(lacquerOptions,index);
        viewTitle.setText(index==0 ? "盒盖 · 龙纹雕刻" : "盒侧 · 浮雕纹样");
        viewDetail.setText(index==0 ? "转动漆盒，观察龙身与云纹在盖面的起伏。"
                : "沿着盒侧旋转，观察纹饰如何延伸到边缘。");
        if(animate) viewer.moveTo(index==0 ? ScanView.LACQUER_FRONT : ScanView.LACQUER_SIDE);
    }

    private void updateLamp(int progress) {
        viewer.setLamp(progress/50f-1f);
        lampDirection.setText(progress<42 ? "侧光向左" : progress>58 ? "侧光向右" : "正面补光");
    }

    private void showCraftStep(int step,boolean animate) {
        styleOptions(craftOptions,step);
        layers.showStep(step,animate);
        viewTitle.setText("工艺示意 · "+craftTitles[step]);
        viewDetail.setText(craftDescriptions[step]);
    }

    private void updatePuppetPanel() {
        styleOptions(puppetOptions,backstage ? 1 : 0);
        joints.setText(puppetJoints ? "隐藏关节" : "看关节");
        joints.setSelected(puppetJoints);
        styleAction(joints,puppetJoints);
        if(puppetJoints) {
            viewTitle.setText("肩、肘、腕");
            viewDetail.setText("移动操纵杆时，肩和肘联动，手腕随前臂调整。");
        } else {
            viewTitle.setText(backstage ? "看操纵杆怎么连" : "试着抬起武将的手");
            viewDetail.setText(backstage ? "拖动手边的杆，比较肩、肘与腕的变化。"
                    : "按住金色圆点向上拖，看看手臂在暖色幕布上的动作。");
        }
    }

    private void applyAngle(int index,boolean animate) {
        setSpin(false);
        setPatternOpen(false);
        viewTitle.setText(titles[index]);
        viewDetail.setText(details[index]);
        styleOptions(angleOptions,index);
        if(animate) viewer.moveTo(angles[index]);
    }

    private LinearLayout createPatternCard() {
        LinearLayout card=column();
        card.setPadding(dp(11),dp(3),dp(11),dp(12));
        card.setBackground(outline(0xffeef1eb,0xffc0d4e0,13));
        card.setElevation(dp(5));
        card.setClickable(true);
        card.setVisibility(View.GONE);
        LinearLayout header=row();
        cardLocation=text("",11,0xff436680);
        header.addView(cardLocation,new LinearLayout.LayoutParams(0,-2,1f));
        TextView close=control("×",24);
        close.setTextColor(0xff284456);
        close.setContentDescription("关闭纹样展签");
        close.setOnClickListener(view -> closePattern());
        header.addView(close,new LinearLayout.LayoutParams(dp(42),dp(44)));
        card.addView(header);
        patternPhoto=new ImageView(this);
        patternPhoto.setScaleType(ImageView.ScaleType.CENTER_CROP);
        patternPhoto.setBackground(outline(0xffd6e2e6,0xffc0d4e0,7));
        patternPhoto.setClipToOutline(true);
        card.addView(patternPhoto,new LinearLayout.LayoutParams(-1,dp(124)));
        cardTitle=text("",15,0xff182e43);
        cardTitle.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        cardTitle.setPadding(0,dp(8),0,0);
        card.addView(cardTitle);
        cardCaption=text("",12,0xff3a5568);
        cardCaption.setPadding(0,dp(4),0,0);
        card.addView(cardCaption);
        return card;
    }

    private void openPattern() {
        showPattern(selectedPattern);
        setPatternOpen(true);
    }

    private void showPattern(PatternRegion region) {
        setSpin(false);
        selectedPattern=region;
        styleOptions(patternOptions,region.ordinal());
        viewTitle.setText(region.title);
        viewDetail.setText(region.hint);
        updatePatternCard();
        viewer.selectPattern(region);
        viewer.moveTo(region.camera);
    }

    private void updatePatternCard() {
        cardLocation.setText(selectedPattern.location);
        cardTitle.setText(selectedPattern.title);
        cardCaption.setText(selectedPattern.caption);
        patternPhoto.setImageBitmap(patternDetails[selectedPattern.ordinal()]);
        patternPhoto.setContentDescription("馆藏扫描贴图中的"+selectedPattern.title+"细节");
    }

    private void styleOptions(TextView[] controls,int index) {
        int accent=accent(), edge=edge(), inactive=controlFill(0xff142837), ink=accentInk();
        for(int i=0;i<controls.length;i++) {
            TextView chip=controls[i];
            boolean selected=i==index;
            chip.setSelected(selected);
            chip.setTypeface(Typeface.DEFAULT,selected ? Typeface.BOLD : Typeface.NORMAL);
            chip.setTextColor(selected ? ink : accent);
            chip.setBackground(outline(selected ? accent : inactive,selected ? accent : edge,10));
        }
    }

    private void styleAction(TextView control,boolean primary) {
        int accent=accent();
        control.setTextColor(primary ? accentInk() : accent);
        control.setBackground(outline(primary ? accent : controlFill(0xff132430),primary ? accent : edge(),10));
    }

    private int accent() {
        if(exhibit==Exhibit.ENAMEL) return 0xfff3d296;
        if(exhibit==Exhibit.GUQIN) return JADE;
        return exhibit==Exhibit.PUPPET ? AMBER : exhibit==Exhibit.LACQUER ? GOLD : BLUE;
    }

    private int edge() {
        if(exhibit==Exhibit.ENAMEL) return 0xff605a53;
        if(exhibit==Exhibit.GUQIN) return QIN_EDGE;
        return exhibit==Exhibit.PUPPET ? SHADOW_EDGE : exhibit==Exhibit.LACQUER ? WARM_EDGE : EDGE;
    }

    private int accentInk() {
        if(exhibit==Exhibit.GUQIN) return 0xff24352b;
        return exhibit==Exhibit.PORCELAIN ? 0xff132b3d : 0xff352019;
    }

    private int controlFill(int porcelainFill) {
        if(exhibit==Exhibit.ENAMEL) return 0xff171e28;
        if(exhibit==Exhibit.GUQIN) return QIN_PANEL;
        return exhibit==Exhibit.PUPPET ? SHADOW_PANEL : exhibit==Exhibit.LACQUER ? WARM_PANEL : porcelainFill;
    }

    private void closePattern() {
        applyAngle(0,true);
    }

    private void setPatternOpen(boolean open) {
        if(patternOpen==open) return;
        patternOpen=open;
        patterns.setText(open ? "收起纹样" : "看纹样");
        patterns.setSelected(open);
        angleRow.setVisibility(open ? View.GONE : View.VISIBLE);
        patternRow.setVisibility(open ? View.VISIBLE : View.GONE);
        viewer.setPatternFocus(open);
        patternCard.animate().cancel();
        if(open) {
            if(patternCard.getVisibility()!=View.VISIBLE) {
                patternCard.setAlpha(0f);
                patternCard.setTranslationX(-dp(34));
            }
            patternCard.setVisibility(View.VISIBLE);
            patternCard.animate().alpha(1f).translationX(0).setDuration(340).start();
        } else {
            patternCard.animate().alpha(0f).translationX(-dp(34)).setDuration(210)
                    .withEndAction(() -> { if(!patternOpen) patternCard.setVisibility(View.GONE); }).start();
        }
    }

    private void setSpin(boolean active) {
        if(spinning==active) return;
        spinning=active;
        spin.setText(active ? "暂停旋转" : "自动旋转");
        viewer.setSpinning(active);
    }

    private void onLoadFailed(Exhibit failed) {
        if(exhibit!=failed) return;
        loading.setText("模型加载失败，点此重试");
        loading.setVisibility(View.VISIBLE);
        loading.setOnClickListener(view -> {
            if(exhibit==Exhibit.PUPPET && puppetMode==PuppetMode.STAGE) showPuppetMode(PuppetMode.STAGE);
            else showExhibit(exhibit);
        });
        setModelControlsEnabled(false);
    }

    private void onModelReady(Exhibit loaded,Bitmap[] images) {
        if(exhibit!=loaded || (loaded==Exhibit.PUPPET && puppetMode==PuppetMode.STAGE)) return;
        loading.setVisibility(View.GONE);
        if(loaded==Exhibit.PORCELAIN) {
            patternDetails=images;
            if(patternOpen) updatePatternCard();
        }
        setModelControlsEnabled(true);
    }

    private void setModelControlsEnabled(boolean enabled) {
        enamelCraft.setEnabled(enabled);
        for(TextView option : enamelOptions) option.setEnabled(enabled);
        patterns.setEnabled(enabled);
        light.setEnabled(enabled);
        craft.setEnabled(enabled);
        joints.setEnabled(enabled);
        resetPose.setEnabled(enabled);
        splitPuppet.setEnabled(enabled);
        layersPuppet.setEnabled(enabled);
        openStage.setEnabled(enabled);
        spin.setEnabled(enabled);
        for(TextView angle : angleOptions) angle.setEnabled(enabled);
        for(TextView angle : lacquerOptions) angle.setEnabled(enabled);
        for(TextView option : puppetOptions) option.setEnabled(enabled);
        for(TextView option : puppetViews) option.setEnabled(enabled);
        for(TextView option : puppetParts) option.setEnabled(enabled);
        for(TextView option : puppetLayers) option.setEnabled(enabled);
        for(TextView option : guqinOptions) option.setEnabled(enabled);
    }

    @Override public void onBackPressed() {
        if(exhibit==Exhibit.GUQIN && audioOpen) setGuqinAudioOpen(false);
        else if(exhibit==Exhibit.ENAMEL && enamelViewpoint!=EnamelViewpoint.WHOLE) {
            showEnamelView(EnamelViewpoint.WHOLE,true);
        }
        else if(patternOpen) closePattern();
        else if(lacquerMode!=LacquerMode.OVERVIEW) showLacquerMode(LacquerMode.OVERVIEW);
        else if(exhibit==Exhibit.PUPPET && puppetMode==PuppetMode.STAGE && puppetJoints) {
            puppetJoints=false;
            puppetStage.showJoints(false);
            updatePuppetPanel();
        }
        else if(exhibit==Exhibit.PUPPET && puppetPart!=null) selectPuppetPart(null);
        else if(exhibit==Exhibit.PUPPET && puppetMode!=PuppetMode.MODEL) showPuppetMode(PuppetMode.MODEL);
        else super.onBackPressed();
    }

    @Override protected void onResume() {
        super.onResume();
        viewer.onResume();
    }

    @Override protected void onPause() {
        super.onPause();
        guqinAudio.stop();
        setSpin(false);
        viewer.stopTransition();
        viewer.finishPatternTransition();
        viewer.onPause();
    }

    private void showProvenance() {
        if(exhibit==Exhibit.ENAMEL) {
            new AlertDialog.Builder(this)
                    .setTitle(exhibit.title)
                    .setMessage("19 世纪初 · 中国 · 剑桥菲茨威廉博物馆藏\n馆藏编号 O.1A-1973\n\n博物馆使用 Artec Leo 扫描实物。展馆沿用原始网格和纹理，按 CC BY 4.0 署名使用。")
                    .setPositiveButton("查看官方扫描",(dialog,which) -> open("https://sketchfab.com/3d-models/incense-burner-667e34f6bfbd4d43a577f8d1ab81d3f7"))
                    .setNeutralButton("查看授权",(dialog,which) -> open("https://creativecommons.org/licenses/by/4.0/"))
                    .setNegativeButton("关闭",null)
                    .show();
            return;
        }
        if(exhibit==Exhibit.GUQIN) {
            new AlertDialog.Builder(this)
                    .setTitle(exhibit.title)
                    .setMessage("明代 · 1634 年 · 大都会艺术博物馆藏\n编号 1999.93a-b\n"
                            +"琴长约 119.4 厘米。展品采用馆方开放的 3D 扫描。")
                    .setPositiveButton("馆藏原页",(dialog,which) -> open(GUQIN_MUSEUM))
                    .setNeutralButton("古琴艺术资料",(dialog,which) -> open(GUQIN_CRAFT))
                    .setNegativeButton("关闭",null)
                    .show();
            return;
        }
        if(exhibit==Exhibit.PUPPET) {
            new AlertDialog.Builder(this)
                    .setTitle(exhibit.title)
                    .setMessage("19 世纪 · 中国 · 大都会艺术博物馆藏\n编号 1982.472.1 · 馆藏照片为公共领域\n\n"
                            +"影人正面纹理来自馆藏照片。背面、厚度、构件间距和镂刻分层为示意。")
                    .setPositiveButton("查看馆藏原图",(dialog,which) -> open(PUPPET_MUSEUM))
                    .setNeutralButton("皮影戏资料",(dialog,which) -> open(PUPPET_CRAFT))
                    .setNegativeButton("关闭",null)
                    .show();
            return;
        }
        if(exhibit==Exhibit.LACQUER) {
            new AlertDialog.Builder(this)
                    .setTitle(exhibit.title)
                    .setMessage("清乾隆时期 · 宫廷作坊\n雅盖隆大学博物馆藏，编号 15570；1069/IV\n"
                            +"3D 扫描由马沃波尔斯卡虚拟博物馆制作，采用 CC0。")
                    .setPositiveButton("馆藏原页",(dialog,which) -> open(LACQUER_MUSEUM))
                    .setNeutralButton("模型来源",(dialog,which) -> open(LACQUER_MODEL))
                    .setNegativeButton("工艺资料",(dialog,which) -> open(LACQUER_CRAFT))
                    .show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("康熙青花人物纹瓶")
                .setMessage("清康熙年间 · 景德镇瓷\n史密森尼学会国立亚洲艺术博物馆\n馆藏编号 F1980.191a-c · 扫描展示瓶身\n馆藏开放数据 CC0")
                .setPositiveButton("馆藏原页",(dialog,which) -> open(MUSEUM))
                .setNeutralButton("模型来源",(dialog,which) -> open(MODEL))
                .setNegativeButton("关闭",null)
                .show();
    }

    private void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));
        } catch(ActivityNotFoundException error) {
            Toast.makeText(this,"设备上没有可打开网页的浏览器",Toast.LENGTH_SHORT).show();
        }
    }

    private LinearLayout column() {
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout=new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private TextView text(String content,int size,int color) {
        TextView view=new TextView(this);
        view.setText(content);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private TextView control(String content,int size) {
        TextView view=text(content,size,CREAM);
        view.setGravity(Gravity.CENTER);
        view.setFocusable(true);
        return view;
    }

    private GradientDrawable outline(int fill,int stroke,int radii) {
        GradientDrawable drawable=new GradientDrawable();
        drawable.setColor(fill);
        drawable.setStroke(dp(1),stroke);
        drawable.setCornerRadius(dp(radii));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value*getResources().getDisplayMetrics().density);
    }
}
