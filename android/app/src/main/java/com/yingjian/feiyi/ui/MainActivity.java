package com.yingjian.feiyi.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Parcelable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.yingjian.feiyi.R;
import com.yingjian.feiyi.data.Models.*;
import com.yingjian.feiyi.databinding.*;
import com.yingjian.feiyi.feature.craft.CraftWorks;
import com.yingjian.feiyi.navigation.AppNavigator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class MainActivity extends AppCompatActivity {
    private static final int CATALOG_SLOTS = 50;
    private enum Experience { STAGE, CREATE }
    private enum MyPage { HOME, FAVORITES, WORKS }

    private ActivityMainBinding shell;
    private FeiyiViewModel model;
    private PageAuthBinding auth;
    private PageDiscoverBinding discover;
    private PageStageBinding stage;
    private PageProfileBinding profile;
    private PageMyCollectionBinding collection;
    private PageDetailBinding detail;
    private CatalogAdapter catalogCards;
    private CatalogCoverLoader catalogCovers;
    private WorksAdapter workCards;
    private LocalWorksAdapter localWorkCards;
    private String pendingWorkExport;
    private boolean registering;
    private boolean lit;
    private boolean updatingStage;
    private boolean catalogRequested;
    private boolean authRequested;
    private boolean cloudWorks;
    private MyPage myPage = MyPage.HOME;
    private int tab = R.id.tab_discover;
    private String catalogQuery = "";
    private Parcelable catalogPosition;
    private long detailId;
    private Experience experience = Experience.STAGE;
    private final ActivityResultLauncher<String> chooseAvatar = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri == null) return;
                new Thread(() -> {
                    Bitmap image = ProfileAvatar.decode(this, uri);
                    runOnUiThread(() -> confirmAvatar(image));
                }, "profile-avatar").start();
            });
    private final ActivityResultLauncher<Void> takeAvatar = registerForActivityResult(
            new ActivityResultContracts.TakePicturePreview(), image -> {
                if (image != null) confirmAvatar(image);
            });
    private final ActivityResultLauncher<String> exportWork = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("image/png"), destination -> {
                String filename = pendingWorkExport;
                pendingWorkExport = null;
                if (destination == null || filename == null) return;
                new Thread(() -> {
                    boolean saved = CraftWorks.exportSaved(this, filename, destination);
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            Snackbar.make(shell.content, saved ? R.string.my_work_exported
                                    : R.string.craft_work_save_failed, Snackbar.LENGTH_SHORT).show();
                        }
                    });
                }, "work-export").start();
            });

    @Override protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        shell = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(shell.getRoot());
        model = new ViewModelProvider(this).get(FeiyiViewModel.class);
        catalogCovers = CatalogCoverLoader.get(this);
        if (savedState != null) {
            tab = savedState.getInt("tab", R.id.tab_discover);
            catalogQuery = savedState.getString("catalogQuery", "");
            catalogPosition = savedState.getParcelable("catalogPosition");
            detailId = savedState.getLong("detail");
            registering = savedState.getBoolean("register");
            lit = savedState.getBoolean("lit");
            authRequested = savedState.getBoolean("myAuth");
            cloudWorks = savedState.getBoolean("myCloud");
            pendingWorkExport = savedState.getString("myWorkExport");
            myPage = MyPage.valueOf(savedState.getString("myPage", MyPage.HOME.name()));
            experience = Experience.CREATE.name().equals(savedState.getString("experience"))
                    ? Experience.CREATE : Experience.STAGE;
        }
        shell.navigation.setOnItemSelectedListener(item -> {
            detailId = 0;
            int selected = item.getItemId();
            if (selected == R.id.tab_stage && tab != selected) experience = Experience.STAGE;
            if (selected == R.id.tab_profile && tab != selected) myPage = MyPage.HOME;
            tab = selected;
            showTab();
            return true;
        });
        shell.navigation.setOnItemReselectedListener(item -> {
            if (detailId != 0) {
                detailId = 0;
                showTab();
            }
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (detailId != 0) {
                    detailId = 0;
                    showTab();
                } else if (auth != null && registering) {
                    setRegisterMode(false);
                } else if (auth != null) {
                    authRequested = false;
                    showTab();
                } else if (tab == R.id.tab_profile && myPage != MyPage.HOME) {
                    openMyPage(MyPage.HOME);
                } else if (tab != R.id.tab_discover) {
                    shell.navigation.setSelectedItemId(R.id.tab_discover);
                } else {
                    finish();
                }
            }
        });
        observeModel();
    }

    private void observeModel() {
        model.signedIn.observe(this, signedIn -> {
            if (!signedIn && authRequested) {
                showAuth();
                return;
            }
            if (signedIn) authRequested = false;
            if (detailId != 0) showDetail(detailId);
            else {
                if (shell.navigation.getSelectedItemId() == tab) showTab();
                else shell.navigation.setSelectedItemId(tab);
            }
        });
        model.busy.observe(this, busy -> {
            visible(shell.progress, busy);
            if (auth != null) auth.submit.setEnabled(!busy);
            if (stage != null) stage.saveWork.setEnabled(!busy);
        });
        model.authError.observe(this, error -> {
            if (auth != null) showText(auth.error, error);
        });
        model.catalog.observe(this, ignored -> { renderCatalog(); renderCollection(); });
        model.catalogNote.observe(this, ignored -> { renderCatalog(); renderCollection(); });
        model.detail.observe(this, ignored -> renderDetail());
        model.detailNote.observe(this, ignored -> renderDetail());
        model.profile.observe(this, ignored -> renderProfile());
        model.works.observe(this, ignored -> renderCollection());
        model.worksNote.observe(this, ignored -> renderCollection());
        model.worksLoading.observe(this, ignored -> renderCollection());
        model.profileNote.observe(this, ignored -> renderProfile());
        model.message.observe(this, message -> {
            if (message == null) return;
            Snackbar reminder = Snackbar.make(shell.content, message, Snackbar.LENGTH_LONG);
            if (shell.navigation.isShown()) reminder.setAnchorView(shell.navigation);
            reminder.show();
            model.message.setValue(null);
        });
        model.savedWork.observe(this, saved -> {
            if (saved == null) return;
            renderStage();
            model.savedWork.setValue(null);
        });
    }

    private void showAuth() {
        clearPage();
        visible(shell.toolbar, false);
        visible(shell.navigation, false);
        auth = PageAuthBinding.inflate(getLayoutInflater(), shell.content, false);
        Work poster = new Work();
        poster.name = "host";
        poster.x = .37f;
        auth.hero.showWork(poster, true, false);
        setRegisterMode(registering);
        auth.switchMode.setOnClickListener(view -> {
            model.authError.setValue(null);
            setRegisterMode(!registering);
        });
        auth.submit.setOnClickListener(view -> {
            hideKeyboard();
            model.authenticate(value(auth.username).trim(), value(auth.password), registering);
        });
        auth.guestAccess.setOnClickListener(view -> {
            authRequested = false;
            registering = false;
            hideKeyboard();
            showTab();
        });
        showText(auth.error, model.authError.getValue());
        auth.submit.setEnabled(!Boolean.TRUE.equals(model.busy.getValue()));
        replace(auth.getRoot(), false);
    }

    private void setRegisterMode(boolean enabled) {
        registering = enabled;
        auth.submit.setText(enabled ? R.string.register : R.string.login);
        auth.switchMode.setText(enabled ? R.string.back_to_login : R.string.register);
    }

    private void showTab() {
        clearPage();
        visible(shell.toolbar, true);
        visible(shell.navigation, true);
        shell.toolbar.setNavigationIcon(null);
        shell.toolbar.setNavigationOnClickListener(null);
        shell.toolbar.setTitle(R.string.app_name);
        if (tab == R.id.tab_stage) {
            shell.toolbar.setTitle(R.string.experience);
            showExperience();
        } else if (tab == R.id.tab_profile) {
            shell.toolbar.setTitle(R.string.profile);
            if (myPage == MyPage.HOME) showProfile();
            else showCollection();
        } else {
            showDiscover();
        }
    }

    private void showDiscover() {
        visible(shell.toolbar, false);
        discover = PageDiscoverBinding.inflate(getLayoutInflater(), shell.content, false);
        catalogCards = new CatalogAdapter(catalogCovers, entry -> {
            hideKeyboard();
            showDetail(entry.id);
        });
        int spans = getResources().getConfiguration().screenWidthDp >= 600 ? 3 : 2;
        discover.items.setLayoutManager(new GridLayoutManager(this, spans));
        discover.items.setAdapter(catalogCards);
        discover.searchQuery.setText(catalogQuery);
        discover.searchQuery.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                catalogQuery = text.toString();
                catalogPosition = null;
                discover.items.scrollToPosition(0);
                renderCatalog();
            }
            @Override public void afterTextChanged(Editable text) {}
        });
        discover.searchQuery.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            hideKeyboard();
            discover.getRoot().requestFocus();
            return true;
        });
        discover.clearSearch.setOnClickListener(view -> discover.searchQuery.setText(""));
        discover.retry.setOnClickListener(view -> model.loadCatalog());
        replace(discover.getRoot(), true);
        discover.getRoot().requestFocus();
        renderCatalog();
        if (!catalogRequested) {
            catalogRequested = true;
            model.loadCatalog();
        }
    }

    private void renderCatalog() {
        if (discover == null) return;
        boolean searching = !CatalogSearch.normalize(catalogQuery).isEmpty();
        List<Heritage> matches = CatalogSearch.match(model.catalog.getValue(), catalogQuery);
        String note = model.catalogNote.getValue();
        boolean catalogReady = !model.catalog.getValue().isEmpty() || note != null;
        List<CatalogAdapter.Slot> cards = new ArrayList<>();
        for (Heritage entry : matches) cards.add(new CatalogAdapter.Slot(entry.id, entry));
        if (!searching && catalogReady) {
            for (int slot = cards.size(); slot < CATALOG_SLOTS; slot++) {
                cards.add(new CatalogAdapter.Slot(-1L - slot, null));
            }
        }
        boolean firstContent = !matches.isEmpty()
                && catalogCards.getCurrentList().stream().noneMatch(card -> card.entry() != null);
        PageDiscoverBinding page = discover;
        catalogCards.submitList(cards, () -> {
            if (discover != page) return;
            if (catalogPosition != null && !matches.isEmpty()) {
                page.items.getLayoutManager().onRestoreInstanceState(catalogPosition);
                catalogPosition = null;
            } else if (firstContent) {
                page.items.scrollToPosition(0);
            }
        });
        page.count.setText(getString(searching ? R.string.catalog_search_count : R.string.catalog_count, matches.size()));
        visible(page.clearSearch, !catalogQuery.isEmpty());
        if (searching && matches.isEmpty() && !model.catalog.getValue().isEmpty()) {
            note = getString(R.string.catalog_empty_search);
        }
        showText(page.message, note);
        visible(page.retry, model.catalogNote.getValue() != null);
    }

    private void showDetail(long id) {
        clearPage();
        detailId = id;
        visible(shell.toolbar, false);
        visible(shell.navigation, false);
        detail = PageDetailBinding.inflate(getLayoutInflater(), shell.content, false);
        detail.detailBack.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        detail.favorite.setOnClickListener(view -> {
            if (!model.canSaveLocalFavorite()) {
                Snackbar.make(detail.getRoot(), R.string.catalog_favorite_error, Snackbar.LENGTH_SHORT).show();
                return;
            }
            boolean selected = model.toggleFavorite(id);
            renderFavorite(selected);
            Snackbar.make(detail.getRoot(), selected ? R.string.catalog_saved_on_device
                    : R.string.catalog_removed_on_device, Snackbar.LENGTH_SHORT).show();
        });
        detail.retry.setOnClickListener(view -> model.openHeritage(id));
        replace(detail.getRoot(), true);
        model.openHeritage(id);
        renderDetail();
    }

    private void renderDetail() {
        if (detail == null) return;
        Heritage entry = model.detail.getValue();
        String note = model.detailNote.getValue();
        boolean ready = entry != null && entry.id == detailId;
        visible(detail.coverFrame, ready);
        visible(detail.introHeading, ready);
        visible(detail.title, ready);
        detail.favorite.setVisibility(ready ? View.VISIBLE : View.INVISIBLE);
        if (ready) {
            catalogCovers.bind(detail.cover, detail.art, entry);
            showText(detail.meta, CatalogAdapter.metaLabel(detail.getRoot(), entry));
            detail.title.setText(entry.title);
            String body = entry.description;
            detail.body.setText(CatalogSearch.normalize(body).isEmpty()
                    ? getString(R.string.catalog_detail_missing) : body);
            renderFavorite(model.isFavorite(detailId));
        } else {
            visible(detail.meta, false);
            detail.body.setText(note == null ? getString(R.string.catalog_detail_loading) : note);
        }
        visible(detail.retry, note != null);
    }

    private void renderFavorite(boolean selected) {
        var button = detail.favorite;
        button.setSelected(selected);
        button.setText(selected ? R.string.catalog_favorited : R.string.catalog_favorite);
        button.setContentDescription(getString(selected ? R.string.catalog_unfavorite : R.string.catalog_favorite));
        button.setIconResource(selected ? R.drawable.ic_catalog_bookmark_filled : R.drawable.ic_catalog_bookmark);
        int tint = MaterialColors.getColor(button, selected
                ? com.google.android.material.R.attr.colorPrimary
                : com.google.android.material.R.attr.colorOnSurface);
        button.setTextColor(tint);
        button.setIconTint(ColorStateList.valueOf(tint));
    }

    private void showExperience() {
        stage = PageStageBinding.inflate(getLayoutInflater(), shell.content, false);
        stage.stage.setOnClickListener(view -> setExperience(Experience.STAGE));
        stage.gallery.setOnClickListener(view -> AppNavigator.openViewer(this, null));
        stage.workshop.setOnClickListener(view -> AppNavigator.openCraftWorkshop(this));
        stage.create.setOnClickListener(view -> setExperience(Experience.CREATE));
        stage.light.setOnClickListener(view -> {
            lit = !lit;
            renderStage();
            stage.stageView.setAlpha(.72f);
            stage.stageView.animate().alpha(1f).setDuration(240).start();
        });
        stage.shape.setOnCheckedStateChangeListener((group, checked) -> {
            if (updatingStage || checked.isEmpty()) return;
            int id = checked.get(0);
            model.draft.shape = id == R.id.warrior ? "warrior" : id == R.id.lady ? "lady" : "scholar";
            renderStage();
        });
        stage.palette.setOnCheckedStateChangeListener((group, checked) -> {
            if (updatingStage || checked.isEmpty()) return;
            int id = checked.get(0);
            model.draft.palette = id == R.id.indigo ? "indigo" : id == R.id.amber ? "amber" : "cinnabar";
            renderStage();
        });
        stage.moveLeft.setOnClickListener(view -> move(-.05f, 0));
        stage.moveRight.setOnClickListener(view -> move(.05f, 0));
        stage.moveUp.setOnClickListener(view -> move(0, -.05f));
        stage.moveDown.setOnClickListener(view -> move(0, .05f));
        stage.rotation.addOnChangeListener((slider, angle, fromUser) -> {
            if (!fromUser) return;
            model.draft.angle = angle;
            stage.stageView.invalidate();
        });
        stage.workName.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (!updatingStage) model.draft.name = s.toString();
            }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        stage.saveWork.setOnClickListener(view -> {
            hideKeyboard();
            if (!Boolean.TRUE.equals(model.signedIn.getValue())) {
                requestSignIn();
                return;
            }
            model.saveWork();
        });
        stage.newWork.setOnClickListener(view -> {
            model.draft = new Work();
            renderStage();
        });
        renderStage();
        replace(stage.getRoot(), true);
    }

    private void setExperience(Experience next) {
        experience = next;
        renderStage();
    }

    private void move(float dx, float dy) {
        model.draft.x = ShadowArtView.clamp(model.draft.x + dx, .08f, .92f);
        model.draft.y = ShadowArtView.clamp(model.draft.y + dy, .22f, .78f);
        stage.stageView.invalidate();
    }

    private void renderStage() {
        if (stage == null) return;
        boolean playing = experience == Experience.STAGE;
        boolean editing = experience == Experience.CREATE;
        stage.heading.setText(playing ? R.string.stage_title : R.string.create_title);
        stage.description.setText(playing ? R.string.stage_copy : R.string.create_copy);
        select(stage.stage, playing);
        select(stage.create, editing);
        visible(stage.light, playing);
        visible(stage.characters, editing);
        visible(stage.editor, editing);
        Work work = model.draft;
        if (playing) {
            work = new Work();
            work.name = "host";
            work.x = .36f;
        }
        stage.stageView.showWork(work, !playing || lit, editing);
        updatingStage = true;
        stage.shape.check("warrior".equals(work.shape) ? R.id.warrior : "lady".equals(work.shape) ? R.id.lady : R.id.scholar);
        if (editing) {
            stage.palette.check("indigo".equals(work.palette) ? R.id.indigo : "amber".equals(work.palette) ? R.id.amber : R.id.cinnabar);
            stage.rotation.setValue(Math.round(work.angle));
            if (!value(stage.workName).equals(work.name)) stage.workName.setText(work.name);
            stage.saveWork.setEnabled(!Boolean.TRUE.equals(model.busy.getValue()));
        }
        updatingStage = false;
    }

    private void select(MaterialButton button, boolean selected) {
        int fill = selected ? MaterialColors.getColor(button, com.google.android.material.R.attr.colorPrimaryContainer)
                : MaterialColors.getColor(button, com.google.android.material.R.attr.colorSurface);
        button.setBackgroundTintList(ColorStateList.valueOf(fill));
        button.setSelected(selected);
    }

    private void showProfile() {
        profile = PageProfileBinding.inflate(getLayoutInflater(), shell.content, false);
        profile.avatarAction.setOnClickListener(view -> chooseAvatarSource());
        profile.edit.setOnClickListener(view -> {
            if (Boolean.TRUE.equals(model.signedIn.getValue())) editProfile();
            else requestSignIn();
        });
        profile.favorites.setOnClickListener(view -> openMyPage(MyPage.FAVORITES));
        profile.myWorks.setOnClickListener(view -> {
            cloudWorks = false;
            openMyPage(MyPage.WORKS);
        });
        profile.personality.setOnClickListener(view -> {
            startActivity(PersonalityActivity.intent(this, model.profileScope(), model.favorites()));
        });
        profile.assistant.setOnClickListener(view -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.my_assistant).setMessage(R.string.my_assistant_pending)
                .setPositiveButton(android.R.string.ok, null).show());
        profile.settings.setOnClickListener(view -> showSettings());
        replace(profile.getRoot(), true);
        renderProfile();
        renderAvatar(ProfileAvatar.load(this));
        model.loadProfile();
    }

    private void renderProfile() {
        if (profile == null) return;
        Profile person = model.profile.getValue();
        boolean signedIn = Boolean.TRUE.equals(model.signedIn.getValue());
        if (person == null) profile.name.setText(signedIn ? R.string.my_member : R.string.my_visitor);
        else profile.name.setText(person.nickname);
        showText(profile.account, person == null ? null : getString(R.string.account_label, person.username));
        showText(profile.bio, person == null ? null : person.bio);
        profile.edit.setText(signedIn ? R.string.edit_profile : R.string.login);
        profile.edit.setEnabled(!signedIn || person != null);
    }

    private void openMyPage(MyPage page) {
        myPage = page;
        showTab();
    }

    private void showCollection() {
        boolean works = myPage == MyPage.WORKS;
        shell.toolbar.setTitle(works ? R.string.my_works : R.string.catalog_favorite);
        shell.toolbar.setNavigationIcon(R.drawable.ic_back);
        shell.toolbar.setNavigationContentDescription(R.string.back);
        shell.toolbar.setNavigationOnClickListener(view -> openMyPage(MyPage.HOME));
        collection = PageMyCollectionBinding.inflate(getLayoutInflater(), shell.content, false);
        visible(collection.source, works);
        if (works) {
            collection.cards.setLayoutManager(new LinearLayoutManager(this));
            workCards = new WorksAdapter(this::workMenu);
            collection.cards.setAdapter(workCards);
            int columns = getResources().getConfiguration().screenWidthDp >= 600 ? 3 : 2;
            collection.localCards.setLayoutManager(new GridLayoutManager(this, columns));
            localWorkCards = new LocalWorksAdapter(this::previewLocalWork);
            collection.localCards.setAdapter(localWorkCards);
            collection.source.check(cloudWorks ? R.id.cloud : R.id.local);
            collection.source.addOnButtonCheckedListener((group, id, checked) -> {
                if (!checked) return;
                cloudWorks = id == R.id.cloud;
                if (cloudWorks) model.loadWorks();
                renderCollection();
            });
        } else {
            collection.cards.setLayoutManager(new GridLayoutManager(this, 2));
            collection.cards.setAdapter(new CatalogAdapter(catalogCovers, entry -> showDetail(entry.id)));
            if (!catalogRequested) {
                catalogRequested = true;
                model.loadCatalog();
            }
        }
        replace(collection.getRoot(), true);
        if (works && cloudWorks) model.loadWorks();
        renderCollection();
    }

    private void renderCollection() {
        if (collection == null) return;
        visible(collection.action, false);
        if (myPage == MyPage.FAVORITES) {
            var favorites = new ArrayList<CatalogAdapter.Slot>();
            for (Heritage entry : model.favorites()) favorites.add(new CatalogAdapter.Slot(entry.id, entry));
            ((CatalogAdapter) collection.cards.getAdapter()).submitList(favorites);
            showText(collection.note, favorites.isEmpty() ? getString(R.string.my_empty_favorites) : null);
            if (favorites.isEmpty()) {
                collection.action.setText(R.string.my_visit_catalog);
                collection.action.setOnClickListener(view -> shell.navigation.setSelectedItemId(R.id.tab_discover));
                visible(collection.action, true);
            }
            return;
        }

        visible(collection.cards, cloudWorks);
        visible(collection.localCards, !cloudWorks);
        if (!cloudWorks) {
            var localWorks = CraftWorks.listSaved(this);
            localWorkCards.submitList(Arrays.asList(localWorks));
            showText(collection.note, localWorks.length == 0 ? getString(R.string.craft_no_works) : null);
            if (localWorks.length == 0) {
                collection.action.setText(R.string.craft_workshop);
                collection.action.setOnClickListener(view -> AppNavigator.openCraftWorkshop(this));
                visible(collection.action, true);
            }
            return;
        }

        if (!Boolean.TRUE.equals(model.signedIn.getValue())) {
            workCards.submitList(Collections.emptyList());
            showText(collection.note, getString(R.string.my_login_for_cloud));
            collection.action.setText(R.string.login);
            collection.action.setOnClickListener(view -> requestSignIn());
            visible(collection.action, true);
            return;
        }
        List<Work> works = model.works.getValue() == null ? Collections.emptyList() : model.works.getValue();
        workCards.submitList(works);
        String note = model.worksNote.getValue();
        if (Boolean.TRUE.equals(model.worksLoading.getValue())) note = getString(R.string.my_loading_cloud);
        else if (note == null && works.isEmpty()) note = getString(R.string.my_empty_cloud);
        showText(collection.note, note);
        collection.action.setText(R.string.reload);
        collection.action.setOnClickListener(view -> model.loadWorks());
        visible(collection.action, model.worksNote.getValue() != null);
    }

    private void previewLocalWork(CraftWorks.SavedWork work) {
        CraftWorks.showPreview(this, work, () -> {
            pendingWorkExport = work.file().getName();
            exportWork.launch(work.title() + ".png");
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (collection != null && myPage == MyPage.WORKS && !cloudWorks) renderCollection();
    }

    private void requestSignIn() {
        registering = false;
        authRequested = true;
        showAuth();
    }

    private void showSettings() {
        boolean signedIn = Boolean.TRUE.equals(model.signedIn.getValue());
        new MaterialAlertDialogBuilder(this).setTitle(R.string.my_settings)
                .setItems(new CharSequence[]{getText(signedIn ? R.string.logout : R.string.login),
                        getText(R.string.my_about)}, (dialog, index) -> {
                    if (index == 1) {
                        new MaterialAlertDialogBuilder(this).setTitle(R.string.my_about)
                                .setMessage(R.string.my_about_summary)
                                .setPositiveButton(android.R.string.ok, null).show();
                    } else if (signedIn) {
                        model.logout();
                    } else requestSignIn();
                }).show();
    }

    private void chooseAvatarSource() {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.my_local_avatar)
                .setItems(new CharSequence[]{getText(R.string.my_take_photo), getText(R.string.my_choose_photo)},
                        (dialog, index) -> {
                            try {
                                if (index == 0) takeAvatar.launch(null);
                                else chooseAvatar.launch("image/*");
                            } catch (android.content.ActivityNotFoundException unavailable) {
                                Snackbar.make(shell.content, R.string.my_avatar_failed, Snackbar.LENGTH_SHORT).show();
                            }
                        }).show();
    }

    private void saveAvatar(Bitmap image) {
        boolean saved = image != null && ProfileAvatar.store(this, image);
        runOnUiThread(() -> {
            if (isDestroyed() || isFinishing()) return;
            if (saved) renderAvatar(ProfileAvatar.load(this));
            else Snackbar.make(shell.content, R.string.my_avatar_failed, Snackbar.LENGTH_SHORT).show();
        });
    }

    private void confirmAvatar(Bitmap image) {
        if (isFinishing() || isDestroyed()) return;
        if (image == null) {
            Snackbar.make(shell.content, R.string.my_avatar_failed, Snackbar.LENGTH_SHORT).show();
            return;
        }
        int side = Math.min(image.getWidth(), image.getHeight());
        Bitmap square = Bitmap.createBitmap(image, (image.getWidth() - side) / 2,
                (image.getHeight() - side) / 2, side, side);
        var preview = new ImageView(this);
        preview.setImageBitmap(square);
        preview.setAdjustViewBounds(true);
        preview.setMaxHeight(Math.round(260 * getResources().getDisplayMetrics().density));
        preview.setContentDescription(getString(R.string.my_avatar_preview));
        new MaterialAlertDialogBuilder(this).setTitle(R.string.my_avatar_preview)
                .setView(preview).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (dialog, which) ->
                        new Thread(() -> saveAvatar(square), "profile-avatar").start())
                .show();
    }

    private void renderAvatar(Bitmap image) {
        if (profile == null) return;
        profile.avatar.setScaleType(image == null ? ImageView.ScaleType.CENTER_INSIDE : ImageView.ScaleType.CENTER_CROP);
        profile.avatar.setImageTintList(image == null ? ColorStateList.valueOf(MaterialColors.getColor(profile.avatar,
                com.google.android.material.R.attr.colorPrimary)) : null);
        if (image == null) profile.avatar.setImageResource(R.drawable.ic_profile);
        else profile.avatar.setImageBitmap(image);
    }

    private void editProfile() {
        Profile current = model.profile.getValue();
        if (current == null) return;
        DialogProfileBinding form = DialogProfileBinding.inflate(getLayoutInflater());
        form.nickname.setText(current.nickname);
        form.bio.setText(current.bio);
        var dialog = new MaterialAlertDialogBuilder(this).setTitle(R.string.edit_profile)
                .setView(form.getRoot()).setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null).show();
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener(view -> {
            String nickname = value(form.nickname).trim();
            if (nickname.isEmpty()) {
                form.nicknameField.setError("请输入昵称");
                return;
            }
            model.saveProfile(nickname, value(form.bio).trim());
            dialog.dismiss();
        });
    }

    private void workMenu(Work work) {
        String[] choices = {getString(R.string.edit_work), getString(R.string.remove)};
        new MaterialAlertDialogBuilder(this).setTitle(work.name).setItems(choices, (dialog, index) -> {
            if (index == 0) {
                model.draft = work.copy();
                shell.navigation.setSelectedItemId(R.id.tab_stage);
                setExperience(Experience.CREATE);
            } else {
                new MaterialAlertDialogBuilder(this).setTitle("删除这件皮影作品？")
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.remove, (confirm, option) -> model.deleteWork(work)).show();
            }
        }).show();
    }

    private void clearPage() {
        rememberCatalogPosition();
        auth = null;
        discover = null;
        stage = null;
        profile = null;
        collection = null;
        detail = null;
    }

    private void rememberCatalogPosition() {
        if (discover != null && discover.items.getLayoutManager() != null) {
            catalogPosition = discover.items.getLayoutManager().onSaveInstanceState();
        }
    }

    private void replace(View view, boolean animate) {
        shell.content.removeAllViews();
        shell.content.addView(view);
        if (animate) {
            view.setAlpha(0f);
            view.animate().alpha(1f).setDuration(160).start();
        }
    }

    private void hideKeyboard() {
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(shell.content.getWindowToken(), 0);
    }

    private void visible(View view, boolean show) { view.setVisibility(show ? View.VISIBLE : View.GONE); }

    private void showText(TextView view, String text) {
        view.setText(text);
        visible(view, text != null && !text.isEmpty());
    }

    private String value(TextView field) { return field.getText() == null ? "" : field.getText().toString(); }

    @Override protected void onSaveInstanceState(Bundle out) {
        rememberCatalogPosition();
        out.putInt("tab", tab);
        out.putString("catalogQuery", catalogQuery);
        out.putParcelable("catalogPosition", catalogPosition);
        out.putLong("detail", detailId);
        out.putBoolean("register", registering);
        out.putBoolean("lit", lit);
        out.putBoolean("myAuth", authRequested);
        out.putBoolean("myCloud", cloudWorks);
        out.putString("myWorkExport", pendingWorkExport);
        out.putString("myPage", myPage.name());
        out.putString("experience", experience.name());
        super.onSaveInstanceState(out);
    }
}
