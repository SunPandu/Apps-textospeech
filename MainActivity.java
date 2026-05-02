package com.textospeech.voicepack2;

import android.Manifest.permission;
import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.preference.PreferenceManager;
import android.provider.MediaStore;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.text.Editable;
import android.text.Layout;
import android.text.Spannable;
import android.text.style.ForegroundColorSpan;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;
import android.view.animation.DecelerateInterpolator;
import android.widget.AdapterView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.behavior.SwipeDismissBehavior;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.snackbar.BaseTransientBottomBar;
import com.google.android.material.snackbar.Snackbar;
import com.textospeech.voicepack2.MainActivity;
import com.textospeech.voicepack2.adapter.LanguageAdapter;
import com.textospeech.voicepack2.adapter.VoiceAdapter;
import com.textospeech.voicepack2.adapter.VoiceItem;
import com.textospeech.voicepack2.animation.GlobalAnimation;
import com.textospeech.voicepack2.animation.LoadingView;
import com.textospeech.voicepack2.audio.AudioPlayerActivity;
import com.textospeech.voicepack2.settings.SettingsActivity;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

	// 🔥 CONSTANTS
	private static final String UTTERANCE_ID   = "TTS_ID";
	private static final String UTTERANCE_SAVE = "TTS_SAVE";

	private static final int REQ_SPEECH              = 100;
	private static final int MIC_PERMISSION_CODE     = 1001;
	private static final int STORAGE_PERMISSION_CODE = 100;

	private static final String KEY_LANG           = "tts_lang";
	private static final String KEY_PITCH          = "tts_pitch";
	private static final String KEY_RATE           = "tts_rate";
	private static final String KEY_EDITTEXT_SIZE  = "edittext_size";
	private static final String KEY_CLEAN_TEXT     = "clean_text_tts";
	private static final String KEY_VOICE          = "tts_voice";
	private static final String KEY_HIGHLIGHT_TTS  = "highlight_tts";

	private static final int MODE_IDLE        = 0;
	private static final int MODE_AUTO_SCROLL = 1;
	private static final int MODE_USER        = 2;

	// 🎨 UI COMPONENTS
	private EditText editText;
	private Spinner language;
	private SeekBar pitch;
	private SeekBar rate;
	private TextView textPitch;
	private TextView textRate;
	private FloatingActionButton speakBtn;

	private LinearLayout bottomSheet;
	private BottomSheetBehavior bottomSheetBehavior;

	private AlertDialog loadingDialog;
	private BottomSheetDialog saveDialog;
	private LoadingView saveProgressBar;
	private TextView saveProgressText;

	private RecyclerView voiceRecycler;
	private VoiceAdapter adapter;
	private List<VoiceItem> currentList = new ArrayList<>();

	private MenuItem micItem;
	private View rootView;

	// 🧠 STATE & FLAGS
	private boolean isSpeaking = false;
	private boolean isSaving = false;
	private boolean isUpdatingUI = false;
	private boolean isUndoRedo = false;
	private boolean isDraggingFab = false;
	private boolean isKeyboardVisible = false;

	private int insetTop = 0;
	private int insetBottom = 0;

	private boolean isUserTouching = false;
	private boolean isAutoScrollEnabled = true;

	private int scrollMode = MODE_IDLE;
	private int scrollRequestId = 0;

	private int lastScrollY = -1;
	private long lastScrollTime = 0;
	
	private float lastTargetX = -1;
	private float lastTargetY = -1;
	
	private int backPressCount = 0;

	// 🔊 TEXT TO SPEECH
	private TextToSpeech tts;
	private boolean ttsReady = false;

	private int pendingUtterances = 0;
	private ArrayList<Locale> localeList = new ArrayList<>();
	private Locale currentLocale;
	private Voice currentVoice;

	private File tempTtsFile;
	private org.json.JSONObject previewJson;

	// ✨ HIGHLIGHT SYSTEM
	private Handler highlightHandler = new Handler();
	private Runnable highlightRunnable;

	private ForegroundColorSpan activeColorSpan;
	private UnderlineSpan activeUnderlineSpan;

	// 📜 SCROLL SYSTEM
	private ValueAnimator currentAnimator;

	// 🎧 AUDIO EFFECTS
	private Equalizer equalizer;
	private BassBoost bassBoost;
	private LoudnessEnhancer loudnessEnhancer;

	// 💾 STORAGE & PREFS
	private SharedPreferences prefs;

	// 🔁 UNDO / REDO
	private java.util.Stack<String> undoStack = new java.util.Stack<>();
	private java.util.Stack<String> redoStack = new java.util.Stack<>();

	private static final int MAX_STACK_SIZE = 100;
	private static final long UNDO_INTERVAL = 800;

	private String lastText = "";
	private long lastEditTime = 0;

	// 📦 FILE & AUDIO META
	private long totalBytes = 0;
	private long estimatedTotalBytes = 1;
	private int synthSampleRate = 22050;
	private int synthChannels = 1;

	// ⚙️ UTIL / CACHE
	private Map<String, Boolean> voiceInstallCache = new HashMap<>();

	private Handler handler = new Handler();
	private Runnable keyboardRunnable;

	// 🎬 ANIMATION
	private final android.animation.TimeInterpolator SMOOTH =
    		new android.view.animation.PathInterpolator(0.25f, 0.1f, 0.25f, 1f);
	
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

		setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);

		getWindow().setSoftInputMode(LayoutParams.SOFT_INPUT_ADJUST_RESIZE);

		prefs = PreferenceManager.getDefaultSharedPreferences(this);
			
		Toolbar toolbar = findViewById(R.id.toolbar);
		setSupportActionBar(toolbar);

		if (getSupportActionBar() != null) {
			getSupportActionBar().setDisplayHomeAsUpEnabled(true);
			getSupportActionBar().setHomeButtonEnabled(true);
			getSupportActionBar().setHomeAsUpIndicator(R.drawable.ic_arrow_left);
			getSupportActionBar().setSubtitle("Mesin Google");
		}

        editText = findViewById(R.id.editText);
        language = findViewById(R.id.language);
        pitch = findViewById(R.id.pitch);
        rate = findViewById(R.id.rate);
        textPitch = findViewById(R.id.textPitch);
        textRate = findViewById(R.id.textRate);
        speakBtn = findViewById(R.id.speak);
		bottomSheet = findViewById(R.id.bottomSheetVoice);
		
		enableDraggableFab(speakBtn);

		setupUndoRedo();

		showLoading("Loading...");

		rootView = findViewById(android.R.id.content);
		
		rootView.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
				public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
					insetTop = insets.getSystemWindowInsetTop();
					insetBottom = insets.getSystemWindowInsetBottom();
					return insets;
				}
			});

		rootView.getViewTreeObserver().addOnGlobalLayoutListener(
			new ViewTreeObserver.OnGlobalLayoutListener() {

				private int lastKeyboardHeight = 0;

				@Override
				public void onGlobalLayout() {

					Rect r = new Rect();
					rootView.getWindowVisibleDisplayFrame(r);

					int screenHeight = rootView.getRootView().getHeight();
					int keypadHeight = screenHeight - r.bottom;

					boolean keyboardNow = keypadHeight > screenHeight * 0.15f;

					if (Math.abs(keypadHeight - lastKeyboardHeight) < 10) return;
					lastKeyboardHeight = keypadHeight;

					if (isDraggingFab) return;

					View parent = (View) speakBtn.getParent();

					float x = parent.getWidth() - speakBtn.getWidth() - 32;
					float y;

					if (keyboardNow) {

						// 🔥 posisi di atas bottomSheet
						float bottomSheetTop = bottomSheet.getTop();

						float marginBottom = 24;
						float marginTop = 24;
						float extraOffset = 40;

						y = bottomSheetTop
							- speakBtn.getHeight()
							- marginBottom
							- extraOffset;

						y = Math.max(insetTop + marginTop, y);

						if (!isKeyboardVisible) {
							isKeyboardVisible = true;

							View linearLayout = findViewById(R.id.linearLayout);
							View frameLayout  = findViewById(R.id.frameLayout);

							GlobalAnimation.hideSmooth(linearLayout, SMOOTH);
							GlobalAnimation.showSmooth(frameLayout, SMOOTH);

							if (bottomSheet != null) {
								bottomSheet.setVisibility(View.GONE);
							}
						}

					} else {

						// 🔥 posisi tengah kanan (safe)
						float centerY = (parent.getHeight() / 2f) - (speakBtn.getHeight() / 2f);

						float minY = insetTop + 24;
						float maxY = parent.getHeight() - speakBtn.getHeight() - insetBottom - 24;

						y = Math.max(minY, Math.min(centerY, maxY));

						if (isKeyboardVisible) {
							isKeyboardVisible = false;

							View linearLayout = findViewById(R.id.linearLayout);
							View frameLayout  = findViewById(R.id.frameLayout);

							GlobalAnimation.showSmooth(linearLayout, SMOOTH);
							GlobalAnimation.hideSmooth(frameLayout, SMOOTH);

							if (bottomSheet != null) {
								bottomSheet.setVisibility(View.VISIBLE);
							}
						}
					}

					// 🔥 APPLY FINAL
					float threshold = 10f;

					// cek apakah posisi berubah signifikan
					if (Math.abs(x - lastTargetX) > threshold || Math.abs(y - lastTargetY) > threshold) {

						speakBtn.animate()
							.x(x)
							.y(y)
							.setDuration(220)
							.setInterpolator(new android.view.animation.OvershootInterpolator())
							.start();

						lastTargetX = x;
						lastTargetY = y;

					} else {
						// perubahan kecil → langsung set (biar smooth realtime)
						speakBtn.setX(x);
						speakBtn.setY(y);
					}
				}
			});

		editText.setVerticalScrollBarEnabled(true);
		editText.setFocusable(true);
		editText.setFocusableInTouchMode(true);
		
		editText.setOnEditorActionListener(new TextView.OnEditorActionListener() {
				@Override
				public boolean onEditorAction(TextView v, int actionId, android.view.KeyEvent event) {
					v.clearFocus();
					return false;
				}
			});

		editText.setOnTouchListener(new View.OnTouchListener() {
				@Override
				public boolean onTouch(View v, MotionEvent event) {
					switch (event.getAction()) {

						case MotionEvent.ACTION_DOWN:
							isUserTouching = true;
							scrollMode = MODE_USER;

							if (currentAnimator != null) {
								currentAnimator.cancel();
							}
							break;

						case MotionEvent.ACTION_UP:
						case MotionEvent.ACTION_CANCEL:
							isUserTouching = false;

							// balik ke auto kalau masih speaking
							if (isSpeaking) {
								scrollMode = MODE_AUTO_SCROLL;
							} else {
								scrollMode = MODE_IDLE;
							}
							break;
					}
					return false;
				}
			});
		
        // Setup TextToSpeech
        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
				@Override
				public void onInit(int status) {

					if (status == TextToSpeech.SUCCESS) {

						ttsReady = true;

						loadSupportedLanguages();

						// 🌍 set language dulu
						int result = tts.setLanguage(Locale.getDefault());

						if (result == TextToSpeech.LANG_MISSING_DATA ||
							result == TextToSpeech.LANG_NOT_SUPPORTED) {

							showToast("Bahasa TTS tidak didukung.");
						}

						// 🎚️ Pitch & Rate
						float savedPitch = Float.parseFloat(
							prefs.getString(KEY_PITCH, "1.0")
						);

						float savedRate = Float.parseFloat(
							prefs.getString(KEY_RATE, "1.0")
						);

						tts.setPitch(savedPitch);
						tts.setSpeechRate(savedRate);

						// 🔊 Audio
						if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
							tts.setAudioAttributes(
								new android.media.AudioAttributes.Builder()
								.setUsage(android.media.AudioAttributes.USAGE_MEDIA)
								.setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
								.build()
							);
						}

						// 🔥🔥🔥 RESTORE VOICE (INI YANG KURANG)
						String savedVoiceName = prefs.getString(KEY_VOICE, null);

						if (savedVoiceName != null) {
							Set<Voice> voices = tts.getVoices();

							if (voices != null) {
								for (Voice v : voices) {
									if (v.getName().equals(savedVoiceName)) {

										tts.setVoice(v); // ✅ apply ke engine
										currentVoice = v;

										break;
									}
								}
							}
						}

						hideLoading();
						
						checkTTS();

					} else {
						showToast("Inisialisasi TTS gagal");
					}
				}
			}, "com.google.android.tts");

		// 🎧 Listener status bicara
		tts.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {

				@Override
				public void onStart(String utteranceId) {

					if (utteranceId == null) return;

					if (UTTERANCE_SAVE.equals(utteranceId)) {

						runOnUiThread(new Runnable() {
								@Override
								public void run() {
									isSaving = true;
									totalBytes = 0;
									showSaveProgressDialog();
								}
							});

						return;
					}
					
					// 🔥 PREVIEW START → HIDE PROGRESS VOICE
					if (utteranceId.startsWith("PREVIEW_")) {

						runOnUiThread(new Runnable() {
								@Override
								public void run() {
									stopLoadingState(); // 🔥 ini yang kita buat
								}
							});

						return;
					}

					// 🔥 MODE SPEAK
					if (utteranceId.startsWith(UTTERANCE_ID)) {

						runOnUiThread(new Runnable() {
								@Override
								public void run() {
									isSpeaking = true;
        							scrollMode = MODE_AUTO_SCROLL; // 🔥 FIX
        							isAutoScrollEnabled = true;    // 🔥 FIX
									speakBtn.setImageResource(R.drawable.ic_stop);
									setMicLoading(false);
									keepScreenOn(true);
								}
							});
					}
				}

				@Override
				public void onRangeStart(
					String utteranceId,
					final int start,
					final int end,
					int frame) {
						
					if (utteranceId == null) return;

					if (utteranceId.startsWith(UTTERANCE_ID)) {
						runOnUiThread(new Runnable() {
								@Override
								public void run() {
									highlightTextRange(start, end);
								}
							});
					}
				}
				
				@Override
				public void onAudioAvailable(String id, byte[] audio) {

					if (!UTTERANCE_SAVE.equals(id)) return;
					if (estimatedTotalBytes <= 0) return;

					totalBytes += audio.length;

					int progress = (int)
						((totalBytes * 100L) / estimatedTotalBytes);

					progress = Math.min(progress, 100);

					updateSaveProgress(progress);
				}
				
				@Override
				public void onBeginSynthesis(
					String utteranceId,
					int sampleRateInHz,
					int audioFormat,
					int channelCount
				) {
					if (!UTTERANCE_SAVE.equals(utteranceId)) return;

					synthSampleRate = sampleRateInHz;
					synthChannels = channelCount;
				}
				
				@Override
				public void onDone(String utteranceId) {

					if (utteranceId == null) return;

					// 🔥 PREVIEW
					if (utteranceId.startsWith("PREVIEW_")) {

						runOnUiThread(new Runnable() {
								@Override
								public void run() {
									float pitch = Float.parseFloat(
										prefs.getString(KEY_PITCH, "1.0")
									);
									float rate = Float.parseFloat(
										prefs.getString(KEY_RATE, "1.0")
									);

									if (tts != null && ttsReady) {
										tts.setPitch(pitch);
										tts.setSpeechRate(rate);
									}
								}
							});
						return;
					}

					// 🔥 SAVE
					if (UTTERANCE_SAVE.equals(utteranceId)) {

						runOnUiThread(new Runnable() {
								@Override
								public void run() {
									isSaving = false;
									isSpeaking = false;
									updateSaveProgress(100);
									
									new Handler().postDelayed(new Runnable() {
											@Override
											public void run() {
												hideSaveProgressDialog();
												exportToPublicMusic(tempTtsFile);
											}
										}, 400);
								}
							});

						return;
					}

					// 🔥 SPEAK DONE
					if (utteranceId.startsWith(UTTERANCE_ID)) {

						pendingUtterances--;

						if (pendingUtterances <= 0) {

							runOnUiThread(new Runnable() {
									@Override
									public void run() {
										isSpeaking = false;
										speakBtn.setImageResource(R.drawable.ic_speaker);
										setMicLoading(false);
										stopHighlight();
										stopAutoScroll();

										new Handler().postDelayed(new Runnable() {
												public void run() {
													keepScreenOn(false);
												}
											}, 500);
									}
								});
						}
					}
				}

				@Override
				public void onStop(
					final String utteranceId,
					boolean interrupted
				) {

					if (utteranceId == null) return;

					runOnUiThread(new Runnable() {
							@Override
							public void run() {

								if (UTTERANCE_SAVE.equals(utteranceId)) {
									isSaving = false;
									updateSaveProgress(0);
									hideSaveProgressDialog();
								}

								if (utteranceId.startsWith(UTTERANCE_ID)) {
									isSpeaking = false;
									speakBtn.setImageResource(R.drawable.ic_speaker);
									setMicLoading(false);
									stopHighlight();
									new Handler().postDelayed(new Runnable(){
											public void run() {
												keepScreenOn(false);
											}
										}, 500);
								}
							}
						});
				}
				
				@Override
				public void onError(String utteranceId) {
					handleTtsError(utteranceId, -1);
				}
				

				@Override
				public void onError(String utteranceId, int errorCode) {
					handleTtsError(utteranceId, errorCode);
				}
			});

		speakBtn.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {

					GlobalAnimation.getAnimationFabClick(v);
					
					if (!ttsReady) return;
					
					if (isSpeaking) {

						tts.stop();
						isSpeaking = false;

						speakBtn.setImageResource(R.drawable.ic_speaker);
						setMicLoading(false);
						stopHighlight();
						
					} else {

						speak();
					}
				}
			});
		
		bottomSheet.setOnTouchListener(new View.OnTouchListener() {
				@Override
				public boolean onTouch(View v, MotionEvent event) {
					if (event.getAction() == MotionEvent.ACTION_DOWN) {
    					return true;
					}
					return false;
				}
			});

		bottomSheetBehavior = BottomSheetBehavior.from(bottomSheet);

		// tinggi yang terlihat saat awal (seperti tombol bawah)
		bottomSheetBehavior.setPeekHeight(70);

		// jangan disembunyikan
		bottomSheetBehavior.setHideable(false);

		// saat aplikasi dibuka
		bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
		bottomSheetBehavior.setFitToContents(true);

		final View overlay = findViewById(R.id.bottomSheetOverlay);
		overlay.setOnTouchListener(new View.OnTouchListener() {
				@Override
				public boolean onTouch(View v, MotionEvent event) {

					if (event.getAction() == MotionEvent.ACTION_DOWN) {

						if (bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED) {
							bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
						}

						return true; // block touch
					}

					return false;
				}
			});

		bottomSheetBehavior.setBottomSheetCallback(
			new BottomSheetBehavior.BottomSheetCallback() {

				@Override
				public void onStateChanged(@NonNull View bottomSheet, int newState) {

					if (newState == BottomSheetBehavior.STATE_EXPANDED) {

						overlay.setVisibility(View.VISIBLE);

					} else if (newState == BottomSheetBehavior.STATE_COLLAPSED) {

						overlay.animate()
							.alpha(0f)
							.setDuration(200)
							.withEndAction(new Runnable() {
								@Override
								public void run() {
									overlay.setVisibility(View.GONE);
								}
							})
							.start();
					}
				}

				@Override
				public void onSlide(@NonNull View bottomSheet, float slideOffset) {

					if (slideOffset > 0) {

						overlay.setVisibility(View.VISIBLE);
						overlay.setAlpha(slideOffset * 0.8f);

					}
				}
			});
			
		voiceRecycler = findViewById(R.id.voiceRecycler);
		voiceRecycler.setLayoutManager(new LinearLayoutManager(this));
		voiceRecycler.addItemDecoration(new RecyclerView.ItemDecoration() {
				@Override
				public void getItemOffsets(Rect outRect, View view, RecyclerView parent, RecyclerView.State state) {
					outRect.top = 8;
					outRect.bottom = 8;
				}
			});

		adapter = new VoiceAdapter(new VoiceAdapter.OnVoiceClick() {
				@Override
				public void onClick(Voice voice) {

					List<VoiceItem> newList = new ArrayList<>();

					for (VoiceItem item : currentList) {

						boolean selected = item.voice.getName().equals(voice.getName());

						newList.add(new VoiceItem(
										item.voice,
										selected,
										selected,
										item.title,
										item.isInstalled
									));
					}

					currentList = newList;
					adapter.submitList(newList);

					if (ttsReady) {
						tts.setVoice(voice);
						currentVoice = voice;

						prefs.edit()
							.putString(KEY_VOICE, voice.getName())
							.apply();

						if (currentLocale != null) {
							previewVoice(currentLocale);
						}
					}
				}
			});

		voiceRecycler.setAdapter(adapter);

		loadPreferences();
		loadPreviewJson();

    }
	
	private void enableDraggableFab(final FloatingActionButton fab) {

		fab.post(new Runnable() {
				@Override
				public void run() {

					View parent = (View) fab.getParent();

					float margin = 16 * getResources().getDisplayMetrics().density;

					// 🔥 END (kanan)
					float x = parent.getWidth() - fab.getWidth() - margin;

					// 🔥 CENTER VERTICAL
					float y = (parent.getHeight() / 2f) - (fab.getHeight() / 2f);

					// 🔥 SAFE AREA (hindari notch & navbar)
					float minY = insetTop + margin;
					float maxY = parent.getHeight() - fab.getHeight() - insetBottom - margin;

					y = Math.max(minY, Math.min(y, maxY));

					fab.setX(x);
					fab.setY(y);
				}
			});

		fab.setOnTouchListener(new View.OnTouchListener() {

				float dX, dY;
				long downTime;

				@Override
				public boolean onTouch(View view, MotionEvent event) {

					View parent = (View) view.getParent();

					switch (event.getAction()) {

						case MotionEvent.ACTION_DOWN:

							isDraggingFab = true;

							dX = view.getX() - event.getRawX();
							dY = view.getY() - event.getRawY();
							downTime = System.currentTimeMillis();
							return true;

						case MotionEvent.ACTION_MOVE:

							float newX = event.getRawX() + dX;
							float newY = event.getRawY() + dY;

							int maxX = parent.getWidth() - view.getWidth();
							int maxY = parent.getHeight() - view.getHeight();

							newX = Math.max(0, Math.min(newX, maxX));
							newY = Math.max(0, Math.min(newY, maxY));

							view.setX(newX);
							view.setY(newY);

							return true;

						case MotionEvent.ACTION_UP:
						case MotionEvent.ACTION_CANCEL:

							isDraggingFab = false;

							long clickDuration = System.currentTimeMillis() - downTime;

							// 🔥 SNAP kiri / kanan (tanpa save)
							float middle = parent.getWidth() / 2f;
							float targetX;

							if (view.getX() >= middle) {
								targetX = parent.getWidth() - view.getWidth() - 16;
							} else {
								targetX = 16;
							}

							view.animate()
								.x(targetX)
								.setDuration(200)
								.start();

							// 🔥 klik biasa
							if (clickDuration < 150) {
								view.performClick();
							}

							return true;
					}

					return false;
				}
			});
	}

	private void loadPreferences() {

		float savedPitch;
		float savedRate;

		try {
			// 🔥 normal case (String)
			savedPitch = Float.parseFloat(prefs.getString(KEY_PITCH, "1.0"));
			savedRate  = Float.parseFloat(prefs.getString(KEY_RATE, "1.0"));
			
			editText.setTextSize(Float.parseFloat(prefs.getString(KEY_EDITTEXT_SIZE, "25")));

		} catch (ClassCastException e) {

			// 🔥 fallback kalau dulu disimpan sebagai float
			savedPitch = prefs.getFloat(KEY_PITCH, 1.0f);
			savedRate  = prefs.getFloat(KEY_RATE, 1.0f);

			// 🔥 convert ke String biar konsisten ke depan
			prefs.edit()
				.putString(KEY_PITCH, String.valueOf(savedPitch))
				.putString(KEY_RATE, String.valueOf(savedRate))
				.apply();
		}

		// 🔥 APPLY KE TTS
		if (tts != null && ttsReady) {
			tts.setPitch(savedPitch);
			tts.setSpeechRate(savedRate);
		}

		// 🔥 LABEL (1.0 = 50%)
		int pitchPercent = Math.round((savedPitch / 2.0f) * 100);
		int ratePercent  = Math.round((savedRate  / 2.0f) * 100);

		textPitch.setText(pitchPercent + "%");
		textRate.setText(ratePercent + "%");

		// 🔥 SEEKBAR
		pitch.setMax(100);
		rate.setMax(100);

		int pitchProgress = Math.round((savedPitch - 0.5f) / 1.5f * 100);
		int rateProgress  = Math.round((savedRate  - 0.5f) / 1.5f * 100);

		isUpdatingUI = true;
		pitch.setProgress(pitchProgress);
		rate.setProgress(rateProgress);
		isUpdatingUI = false;
		
		pitch.setThumbOffset(0);
		rate.setThumbOffset(0);
		
		pitch.setOnTouchListener(simpleTouchSeek());
		rate.setOnTouchListener(simpleTouchSeek());
		
		pitch.setOnSeekBarChangeListener(simpleSeek(textPitch, true));
		rate.setOnSeekBarChangeListener(simpleSeek(textRate, false));
	}
	
	private SeekBar.OnSeekBarChangeListener simpleSeek(final TextView label, final boolean isPitch) {

		return new SeekBar.OnSeekBarChangeListener() {

			Drawable thumbVisible = ContextCompat.getDrawable(label.getContext(), R.drawable.design_thumb_square);
			Drawable thumbHidden = ContextCompat.getDrawable(label.getContext(), R.drawable.design_thumb_empty);

			@Override
			public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {

				if (isUpdatingUI) return;

				float max = seekBar.getMax();
				float value = 0.5f + (progress / max) * 1.5f;

				// 🔥 SNAP ke 1.0
				if (Math.abs(value - 1.0f) < 0.03f) {
					value = 1.0f;
				}

				int percent = Math.round((value / 2.0f) * 100);
				label.setText(percent + "%");

				if (ttsReady && tts != null) {
					if (isPitch) {
						tts.setPitch(value);
						prefs.edit().putString(KEY_PITCH, String.valueOf(value)).apply();
					} else {
						tts.setSpeechRate(value);
						prefs.edit().putString(KEY_RATE, String.valueOf(value)).apply();
					}
				}
			}
			
			@Override
			public void onStartTrackingTouch(SeekBar seekBar) {
				// 🔥 Muncul thumb
				seekBar.setThumb(thumbVisible);
				label.animate().scaleX(1.05f).scaleY(1.05f).setDuration(120).start();
				seekBar.animate().scaleX(1.05f).scaleY(1.05f).setDuration(120).start();
				seekBar.setElevation(8f);
			}

			@Override
			public void onStopTrackingTouch(SeekBar seekBar) {
				// 🔥 Hilang thumb
				seekBar.setThumb(thumbHidden);
				label.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
				seekBar.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
				seekBar.setElevation(0f);
			}
		};
	}

	private SeekBar.OnTouchListener simpleTouchSeek() {
		return new SeekBar.OnTouchListener() {
			@Override
			public boolean onTouch(View action, MotionEvent event) {
				action.setAlpha(0.7f);
				if (event.getAction() == MotionEvent.ACTION_UP) {
					action.setAlpha(1f);
				}
				return false;
			}
		};
	}

	private LanguageAdapter languageAdapter;
	boolean isUserTouch = false;

	private void loadSupportedLanguages() {

		localeList.clear();

		ArrayList<Locale> locales = new ArrayList<>();

		Set<Locale> available = tts.getAvailableLanguages();
		if (available == null) return;

		for (Locale locale : available) {

			if (locale == null) continue;

			int res = tts.isLanguageAvailable(locale);

			if (res >= TextToSpeech.LANG_AVAILABLE) {

				String lang = locale.getLanguage();
				String country = locale.getCountry();

				// ❌ Hapus bahasa Ibrani
				if ("he".equals(lang) || "iw".equals(lang) || "IL".equals(country)) {
					continue;
				}

				locales.add(locale);
			}
		}

		// ✅ Sort sekali saja (pakai Collator biar rapi semua bahasa)
		final java.text.Collator collator =
            java.text.Collator.getInstance(Locale.getDefault());

		locales.sort(new java.util.Comparator<Locale>() {
				@Override
				public int compare(Locale a, Locale b) {
					return collator.compare(a.getDisplayLanguage(), b.getDisplayLanguage());
				}
			});

		localeList.addAll(locales);

		// =========================
		// INIT / UPDATE ADAPTER
		// =========================
		if (languageAdapter == null) {
			languageAdapter = new LanguageAdapter(this, localeList);
			language.setAdapter(languageAdapter);
		} else {
			languageAdapter.clear();
			languageAdapter.addAll(localeList);
			languageAdapter.notifyDataSetChanged();
		}

		// =========================
		// LOAD PREFERENCE
		// =========================
		int savedIndex = prefs.getInt(KEY_LANG, -1);

		if (savedIndex < 0 || savedIndex >= localeList.size()) {
			savedIndex = 0;
		}

		if (!localeList.isEmpty()) {

			currentLocale = localeList.get(savedIndex);
			language.setSelection(savedIndex);

			// 🔥 sync highlight (PENTING)
			languageAdapter.setSelectedPosition(savedIndex);

			if (tts != null && ttsReady) {
				tts.setLanguage(currentLocale);
				showVoiceSelector(currentLocale);
			}
		}

		// LISTENER
		language.setOnTouchListener(new View.OnTouchListener() {
				@Override
				public boolean onTouch(View v, MotionEvent event) {
					isUserTouch = true;
					return false;
				}
			});

		language.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {

				@Override
				public void onNothingSelected(AdapterView<?> parent) {}

				@Override
				public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {

					// ❌ abaikan kalau bukan dari interaksi user
					if (!isUserTouch) return;

					isUserTouch = false;

					if (view == null) return;

					int lastLang = prefs.getInt(KEY_LANG, -1);

					// 🔥 skip kalau sama
					if (position == lastLang) return;

					// 🔥 update highlight
					languageAdapter.setSelectedPosition(position);

					currentLocale = localeList.get(position);

					prefs.edit()
						.putInt(KEY_LANG, position)
						.putString("current_lang_code", currentLocale.getLanguage())
						.apply();

					if (tts != null && ttsReady) {
						tts.setLanguage(currentLocale);
						currentVoice = null;
						showVoiceSelector(currentLocale);
					}
				}
			});
	}

	private void showVoiceSelector(final Locale locale) {

		currentLocale = locale;

		if (!ttsReady || tts == null || locale == null) return;

		// 🔥 Load sekali saja
    	if (VoiceGenderManager.isEmpty()) {
        	VoiceGenderManager.load(this);
    	}

		Set<Voice> voices = tts.getVoices();

		if (voices == null || voices.isEmpty()) {
			showToast("Voice tidak tersedia");
			return;
		}

		ArrayList<Voice> voiceList = new ArrayList<Voice>(voices);

		Collections.sort(voiceList, new Comparator<Voice>() {
				public int compare(Voice a, Voice b) {
					return a.getName().compareToIgnoreCase(b.getName());
				}
			});

		String savedVoiceName = prefs.getString(KEY_VOICE, null);

		List<VoiceItem> newList = new ArrayList<>();

		for (Voice voice : voiceList) {

			if (voice == null) continue;

			Locale vLocale = voice.getLocale();
			String name = voice.getName();

			if (vLocale == null || name == null) continue;

			// Filter bahasa dan negara 
			if (!locale.getCountry().equalsIgnoreCase(vLocale.getCountry())) continue;
			if (!locale.getLanguage().equalsIgnoreCase(vLocale.getLanguage())) continue;

			// Hindari voice yang butuh internet (opsional)
			if (voice.isNetworkConnectionRequired()) continue;

			// Hindari nama aneh (opsional ringan)
			if (name.contains("#")) continue;

			// 🔥 SIMPAN STATUS INSTALL
    		boolean isNotInstalled = voice.getFeatures() != null 
				&& voice.getFeatures().contains("notInstalled");

			boolean isInstalled = !isNotInstalled;

    		voiceInstallCache.put(name, isNotInstalled);

			boolean selected = name.equals(savedVoiceName);

			// 🔥 Ambil gender (auto + fallback)
			String type = VoiceGenderManager.getGender(voice);

			// 🔥 Format nama biar lebih enak dibaca
			String country = (vLocale != null)
				? (!vLocale.getDisplayCountry().isEmpty()
				? vLocale.getDisplayCountry()
				: vLocale.getDisplayLanguage())
				: "";

			String title = country + " • " + type;

			newList.add(new VoiceItem(
							voice,
							selected,
							false,
							title,
							isInstalled // 🔥 masuk sini
						));
		}

		currentList = newList;
		adapter.submitList(newList);
	}

	private String getPreviewText(Locale locale) {

		if (locale == null || previewJson == null)
			return "Text to speech preview.";

		try {
			String lang = locale.getLanguage();
			String country = locale.getCountry();

			// prioritas: lang-country
			String fullKey = lang + "-" + country;

			if (previewJson.has(fullKey)) {
				return previewJson.getString(fullKey);
			}

			// fallback: lang saja
			if (previewJson.has(lang)) {
				return previewJson.getString(lang);
			}

		} catch (Exception e) {
			e.printStackTrace();
		}

		return "Text to speech preview.";
	}

	private void previewVoice(Locale locale) {

		if (tts == null || !ttsReady) return;

		if (isVolumeZero()) {
			showToast("Volume 0, naikkan dulu volumenya!");
			return;
		}

		// 🔥 simpan setting user
		final float originalPitch = Float.parseFloat(prefs.getString(KEY_PITCH, "1.0"));
		final float originalRate  = Float.parseFloat(prefs.getString(KEY_RATE, "1.0"));

		// 🔥 pakai default untuk preview
		tts.setPitch(1.0f);
		tts.setSpeechRate(1.0f);

		tts.stop();

		String previewText = getPreviewText(locale);
		String previewId = "PREVIEW_" + System.currentTimeMillis();

		Bundle params = new Bundle();
		params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, previewId);

		tts.speak(previewText, TextToSpeech.QUEUE_FLUSH, params, previewId);

		// 🔥 restore setting (tetap pakai delay sederhana)
		new Handler().postDelayed(new Runnable() {
				public void run() {
					if (tts != null && ttsReady) {
						tts.setPitch(originalPitch);
						tts.setSpeechRate(originalRate);
					}
				}
			}, 1500);
	}

	private void stopLoadingState() {

		List<VoiceItem> doneList = new ArrayList<>();

		for (VoiceItem item : currentList) {
			doneList.add(new VoiceItem(
							 item.voice,
							 item.isSelected,
							 false,
							 item.title,
							 item.isInstalled
						 ));
		}

		currentList = doneList;
		adapter.submitList(doneList);
	}

	private void loadPreviewJson() {
		try {
			java.io.InputStream is = getAssets().open("tts_preview.json");

			int size = is.available();
			byte[] buffer = new byte[size];
			is.read(buffer);
			is.close();

			String json = new String(buffer, "UTF-8");
			previewJson = new org.json.JSONObject(json);

		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private void speak() {

		if (!ttsReady) return;

		if (isVolumeZero()) {
			showToast("Volume 0, naikkan dulu volume nya!");
			return;
		}

		String text = editText.getText().toString();

		if (text == null || text.trim().isEmpty()) return;

		text = cleanTextForTtsSafe(text);

		if (text == null || text.trim().isEmpty()) return;

		isAutoScrollEnabled = true;
		scrollMode = MODE_AUTO_SCROLL;

		setMicLoading(true);

		tts.stop();

		if (currentVoice != null) {
			tts.setVoice(currentVoice);
		} else if (currentLocale != null) {
			tts.setLanguage(currentLocale);
		}

		boolean enabled = prefs.getBoolean(KEY_HIGHLIGHT_TTS, true);  

		if (enabled) {

			Bundle params = new Bundle();
			params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, UTTERANCE_ID);

			tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, UTTERANCE_ID);

		} else {

			speakChunked(text);

		}
	}

	private void speakChunked(String text) {
		int max = 300;
		pendingUtterances = 0;

		for (int i = 0; i < text.length(); i += max) {

			String part = text.substring(
				i,
				Math.min(text.length(), i + max)
			).trim();

			if (!part.isEmpty()) {

				pendingUtterances++;

				String id = UTTERANCE_ID + "_" + System.currentTimeMillis() + "_" + i;

				Bundle params = new Bundle();
				params.putString(
					TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID,
					id
				);

				tts.speak(part, TextToSpeech.QUEUE_ADD, params, id);
			}
		}
	}

	private String cleanTextForTtsSafe(String text) {

		boolean cleanEnabled = prefs.getBoolean(KEY_CLEAN_TEXT, true);

		if (!cleanEnabled) return text;

		StringBuilder result = new StringBuilder(text.length());

		for (int i = 0; i < text.length(); ) {
			int cp = text.codePointAt(i);
			int count = Character.charCount(cp);

			result.append(mapCodePoint(cp, count));

			i += count;
		}

		return result.toString();
	}

	private String mapCodePoint(int cp, int count) {

		if (Character.isLetterOrDigit(cp) ||
			isSupportedLanguage(cp)) {
			return new String(Character.toChars(cp));
		}

		if (Character.isWhitespace(cp)) {
			return " ";
		}

		if (cp == '.' || cp == ',' || cp == '?' || cp == '!') {
			return new String(Character.toChars(cp));
		}

		// emoji & simbol → spasi sebanyak panjangnya
		return repeatSpace(count);
	}
    
	private boolean isSupportedLanguage(int cp) {

		Character.UnicodeBlock block = Character.UnicodeBlock.of(cp);

		return block == Character.UnicodeBlock.ARABIC ||
			block == Character.UnicodeBlock.ARABIC_SUPPLEMENT ||
			block == Character.UnicodeBlock.ARABIC_EXTENDED_A ||

			block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS || // Cina
			block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A ||

			block == Character.UnicodeBlock.HIRAGANA || // Jepang
			block == Character.UnicodeBlock.KATAKANA ||

			block == Character.UnicodeBlock.HANGUL_SYLLABLES || // Korea
			block == Character.UnicodeBlock.HANGUL_JAMO;
	}

	private String repeatSpace(int count) {
		char[] arr = new char[count];
		Arrays.fill(arr, ' ');
		return new String(arr);
	}

	private void highlightTextRange(int start, int end) {

		boolean enabled = prefs.getBoolean(KEY_HIGHLIGHT_TTS, true);
		if (!enabled) return;

		Editable editable = editText.getText();
		if (editable == null || editable.length() == 0) return;

		// 🔥 VALIDASI RANGE
		int safeStart = Math.max(0, Math.min(start, editable.length()));
		int safeEnd = Math.max(0, Math.min(end, editable.length()));
		if (safeStart >= safeEnd) return;

		// 🔥 HAPUS SPAN LAMA (tanpa scan semua)
		if (activeColorSpan != null) {
			editable.removeSpan(activeColorSpan);
		}
		if (activeUnderlineSpan != null) {
			editable.removeSpan(activeUnderlineSpan);
		}

		// 🔥 BUAT SPAN BARU (1x saja)
		activeColorSpan = new ForegroundColorSpan(
			ContextCompat.getColor(this, R.color.colorPrimary)
		);

		activeUnderlineSpan = new UnderlineSpan();

		editable.setSpan(activeColorSpan, safeStart, safeEnd,
						 Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

		editable.setSpan(activeUnderlineSpan, safeStart, safeEnd,
						 Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);

		if (isAutoScrollEnabled && !isUserTouching) {

			// 🔥 jangan spam startAutoScroll
			if (scrollMode != MODE_AUTO_SCROLL) {
				startAutoScroll();
			}

			final int finalStart = safeStart; // 🔥 capture aman

			editText.postDelayed(new Runnable() {
					@Override
					public void run() {
						scrollToRange(finalStart);
					}
				}, 16);
		}
	}

	public void stopHighlight() {

		boolean enabled = prefs.getBoolean(KEY_HIGHLIGHT_TTS, true);

		if (highlightHandler != null && highlightRunnable != null) {
			highlightHandler.removeCallbacks(highlightRunnable);
		}

		if (!enabled) return;

		Editable editable = editText.getText();
		if (editable == null) return;

		// 🔥 HAPUS HANYA SPAN AKTIF
		if (activeColorSpan != null) {
			editable.removeSpan(activeColorSpan);
			activeColorSpan = null;
		}

		if (activeUnderlineSpan != null) {
			editable.removeSpan(activeUnderlineSpan);
			activeUnderlineSpan = null;
		}

		stopAutoScroll();
	}

	private void scrollToRange(final int start) {

		if (scrollMode != MODE_AUTO_SCROLL) return;

		final int requestId = ++scrollRequestId;

		editText.post(new Runnable() {
				public void run() {
					if (requestId != scrollRequestId) return;
					if (scrollMode != MODE_AUTO_SCROLL) return;

					if (editText == null || editText.getText() == null) return;
					if (editText.getLayout() == null) return;
					if (editText.getHeight() == 0) return;

					int textLength = editText.getText().length();
					if (textLength == 0) return;

					int safeStart = Math.max(0, Math.min(start, textLength - 1));

					Layout layout = editText.getLayout();

					int line = layout.getLineForOffset(safeStart);

					int lineTop = layout.getLineTop(line);
					int lineBottom = layout.getLineBottom(line);
					int lineCenter = (lineTop + lineBottom) / 2;

					int viewHeight = editText.getHeight();
					int contentHeight = layout.getHeight();

					int currentY = editText.getScrollY();

					// 🔥 DETEKSI DEKAT BAWAH
					boolean isNearBottom =
						(currentY + viewHeight) >= (contentHeight - viewHeight * 0.25f);

					int extraPadding = isNearBottom ? 0 : viewHeight / 2;

					int finalContentHeight = contentHeight + extraPadding;

					if (finalContentHeight <= viewHeight) return;

					int target = lineCenter - (viewHeight / 2);
					int maxScroll = finalContentHeight - viewHeight;

					target = Math.max(0, Math.min(target, maxScroll));

					// 🔥 STOP kalau sudah dekat
					if (Math.abs(currentY - target) < 5) return;

					long now = System.currentTimeMillis();

					// 🔥 ANTI JITTER
					if (Math.abs(target - currentY) < 20 &&
						Math.abs(target - lastScrollY) < 25 &&
						(now - lastScrollTime) < 40) {
						return;
					}

					lastScrollY = target;
					lastScrollTime = now;

					int distance = Math.abs(target - currentY);

					// 🔥 STOP animasi lama
					if (currentAnimator != null) {
						currentAnimator.cancel();
					}

					if (distance > 250) {
						smoothScrollEditText(currentY, target);
					} else {
						editText.scrollTo(0, target);
					}
				}
			});
	}

	private void smoothScrollEditText(int fromY, int toY) {

		currentAnimator = ValueAnimator.ofInt(fromY, toY);
		currentAnimator.setDuration(180);
		currentAnimator.setInterpolator(new DecelerateInterpolator());

		currentAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
				@Override
				public void onAnimationUpdate(ValueAnimator animation) {
					int value = (int) animation.getAnimatedValue();
					editText.scrollTo(0, value);
				}
			});

		currentAnimator.start();
	}

	private void stopAutoScroll() {

		scrollMode = MODE_IDLE;

		if (currentAnimator != null) {
			currentAnimator.cancel();
			currentAnimator = null;
		}
	}

	private void startAutoScroll() {
    	scrollMode = MODE_AUTO_SCROLL;
    	isAutoScrollEnabled = true;
	}

	private void keepScreenOn(boolean on) {
		if (on) {
			getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		} else {
			getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
		}
	}

	private void handleTtsError(final String utteranceId, final int errorCode) {

		if (UTTERANCE_SAVE.equals(utteranceId)) {

			runOnUiThread(new Runnable() {
					@Override
					public void run() {
						isSaving = false;
						hideLoading();

						if (errorCode != -1) {
							showToast("Gagal menyimpan audio (" + getErrorMessage(errorCode) + ")");
						} else {
							showToast("Gagal menyimpan audio");
						}
					}
				});

			return;
		}

		runOnUiThread(new Runnable() {
				@Override
				public void run() {
					isSpeaking = false;
					speakBtn.setImageResource(R.drawable.ic_speaker);
					setMicLoading(false);
					stopHighlight();

					if (errorCode != -1) {
						showToast(getErrorMessage(errorCode));
					}
				}
			});
	}

	private String getErrorMessage(int code) {

		switch (code) {

			case TextToSpeech.ERROR_NETWORK:
				return "Koneksi bermasalah";

			case TextToSpeech.ERROR_NETWORK_TIMEOUT:
				return "Koneksi timeout";

			case TextToSpeech.ERROR_SYNTHESIS:
				return "Gagal membuat suara";

			case TextToSpeech.ERROR_NOT_INSTALLED_YET:
				return "Voice belum terinstall";

			case TextToSpeech.ERROR_OUTPUT:
				return "Output audio error";

			case TextToSpeech.ERROR_SERVICE:
				return "Service error";

			default:
				return "Error tidak diketahui (" + code + ")";
		}
	}

    @Override
	protected void onDestroy() {

		handler.removeCallbacksAndMessages(null);
    	highlightHandler.removeCallbacksAndMessages(null);

		if (keyboardRunnable != null) {
			rootView.removeCallbacks(keyboardRunnable);
		}

		if (rootView != null) {
			rootView.getViewTreeObserver().removeOnGlobalLayoutListener(
                new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {}
                }
			);
		}

		if (equalizer != null) {
			equalizer.release();
		}

		if (bassBoost != null) {
			bassBoost.release();
		}

		if (loudnessEnhancer != null) {
			loudnessEnhancer.release();
		}

		if (tts != null) {
			tts.stop();
			tts.shutdown();
		}

		super.onDestroy();
	}

	private void setupUndoRedo() {

		final ImageButton btnUndo = findViewById(R.id.undo);
		final ImageButton btnRedo = findViewById(R.id.redo);

		updateUndoRedoState(btnUndo, btnRedo);

		editText.addTextChangedListener(new android.text.TextWatcher() {
				@Override
				public void beforeTextChanged(CharSequence s, int start, int count, int after) {

					if (!isUndoRedo) {
						lastText = s.toString();
					}
				}

				@Override
				public void onTextChanged(CharSequence s, int start, int before, int count) {}

				@Override
				public void afterTextChanged(android.text.Editable s) {

					if (isUndoRedo) return;

					String current = s.toString();
					long now = System.currentTimeMillis();

					boolean saveState = false;

					// 1. spasi
					if (current.endsWith(" ")) {
						saveState = true;
					}

					// 2. enter
					if (current.endsWith("\n")) {
						saveState = true;
					}

					// 3. paste teks
					if (Math.abs(current.length() - lastText.length()) > 5) {
						saveState = true;
					}

					// 4. user berhenti mengetik
					if (now - lastEditTime > UNDO_INTERVAL) {
						saveState = true;
					}

					if (saveState && !current.equals(lastText)) {

						undoStack.push(lastText);

						if (undoStack.size() > MAX_STACK_SIZE) {
							undoStack.remove(0);
						}

						redoStack.clear();
						lastEditTime = now;
					}

					updateUndoRedoState(btnUndo, btnRedo);
				}
			});

		// UNDO
		btnUndo.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					if (!undoStack.isEmpty()) {

						isUndoRedo = true;

						String current = editText.getText().toString();
						redoStack.push(current);

						String previous = undoStack.pop();

						editText.setText(previous);
						editText.setSelection(previous.length());

						isUndoRedo = false;

						updateUndoRedoState(btnUndo, btnRedo);
					}
				}
			});

		// REDO
		btnRedo.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					if (!redoStack.isEmpty()) {

						isUndoRedo = true;

						String current = editText.getText().toString();
						undoStack.push(current);

						String redoText = redoStack.pop();

						editText.setText(redoText);
						editText.setSelection(redoText.length());

						isUndoRedo = false;

						updateUndoRedoState(btnUndo, btnRedo);
					}
				}
			});
	}

	private void updateUndoRedoState(ImageButton undo, ImageButton redo) {

		undo.setEnabled(!undoStack.isEmpty());
		redo.setEnabled(!redoStack.isEmpty());

		undo.setAlpha(undo.isEnabled() ? 1f : 0.3f);
		redo.setAlpha(redo.isEnabled() ? 1f : 0.3f);
	}

	@Override
	public boolean onCreateOptionsMenu(Menu menu) {
		getMenuInflater().inflate(R.menu.action_menu_main, menu);

		micItem = menu.findItem(R.id.item_microphone);

		setMicLoading(false); // default icon

		return true;
	}

	@Override
	public boolean onOptionsItemSelected(android.view.MenuItem item) {

		if (item.getItemId() == R.id.item_microphone) 
			startVoiceInput();

		if (item.getItemId() == R.id.item_more)
			showBottomSheetMenu();

		return super.onOptionsItemSelected(item);
	}

	private void setMicLoading(boolean loading) {

		if (micItem == null) return;

		if (loading) {
			int containerSize = (int) (getResources().getDisplayMetrics().density * 48);
			int progressSize = (int) (getResources().getDisplayMetrics().density * 24);

			FrameLayout frame = new FrameLayout(this);

			FrameLayout.LayoutParams frameParams = new FrameLayout.LayoutParams(
        		containerSize, containerSize
			);
			frame.setLayoutParams(frameParams);

			FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
        		progressSize, progressSize
			);
			params.gravity = Gravity.CENTER;


			ProgressBar pb = new ProgressBar(this, null, android.R.attr.progressBarStyleSmall);
			pb.setLayoutParams(params);

			// 🔥 warna putih (ikut ActionBar)
			if (pb.getIndeterminateDrawable() != null) {
				pb.getIndeterminateDrawable().setTint(Color.WHITE);
			}

			frame.addView(pb);

			micItem.setActionView(frame);
			micItem.setEnabled(false);

		} else {
			micItem.setActionView(null);
			micItem.setIcon(R.drawable.ic_microphone);
			micItem.setEnabled(true);
		}
	}

	private Runnable resetBackCount = new Runnable() {
		@Override
		public void run() {
			backPressCount = 0;
		}
	};

	@Override
	public boolean onSupportNavigateUp() {
		// 🔥 default behavior (punyamu)
		handleBackPress();
		return true;
	}

	@Override
	public void onBackPressed() {

		if (bottomSheetBehavior.getState() == BottomSheetBehavior.STATE_EXPANDED) {
			bottomSheetBehavior.setState(BottomSheetBehavior.STATE_COLLAPSED);
			return; // 🔥 STOP di sini, jangan lanjut exit
		}

		handleBackPress();
	}

	private void handleBackPress() {

		backPressCount++;

		if (backPressCount >= 3) {
			finish();
		} 

		// else showToast(getString(R.string.press_again_exit, (3 - backPressCount)));

		handler.removeCallbacks(resetBackCount);
		handler.postDelayed(resetBackCount, 2000); // reset jika 2 detik tidak ditekan
	}

	private boolean checkStoragePermission() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
			return checkSelfPermission(permission.READ_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED &&
				checkSelfPermission(permission.WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
		}
		return true;
	}

	private void requestStoragePermission() {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
			requestPermissions(new String[] { 
								   permission.READ_EXTERNAL_STORAGE,
								   permission.WRITE_EXTERNAL_STORAGE
							   },
							   STORAGE_PERMISSION_CODE);
		}
	}

	private boolean checkMicPermission() {
		if (ContextCompat.checkSelfPermission(this, permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
			ActivityCompat.requestPermissions(this, new String[]{permission.RECORD_AUDIO}, MIC_PERMISSION_CODE);
			return false;
		}
		return true;
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {

		super.onRequestPermissionsResult(requestCode, permissions, grantResults);
		if (requestCode == MIC_PERMISSION_CODE) {
			if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
				return;
			} else {
				showToast(getString(R.string.mic_permission_required));
			}
		}
		if (requestCode == STORAGE_PERMISSION_CODE) {
			if (grantResults.length >= 2 &&
    			grantResults[0] == PackageManager.PERMISSION_GRANTED &&
    			grantResults[1] == PackageManager.PERMISSION_GRANTED) {
				return;
			} else {
				showToast("Akses di tolak.");
			}
		}
	}

	private void showBottomSheetMenu() {

		final BottomSheetDialog dialog = new BottomSheetDialog(this);
		View view = getLayoutInflater().inflate(R.layout.design_bottom_sheet_menu, null);

		if (view == null) return;

		dialog.setContentView(view);

		View sheetView = dialog.findViewById(
			com.google.android.material.R.id.design_bottom_sheet);

		if (sheetView != null) {
			sheetView.setBackgroundResource(R.drawable.design_bottom_sheet_background);

			View parent = (View) sheetView.getParent();

			int pad = (int) (getResources().getDisplayMetrics().density * 8);
			parent.setPadding(pad, 0, pad, 0);
		}

		dialog.setOnShowListener(new android.content.DialogInterface.OnShowListener() {
				@Override
				public void onShow(android.content.DialogInterface d) {
					BottomSheetDialog d2 = (BottomSheetDialog) d;

					View sheet = d2.findViewById(
						com.google.android.material.R.id.design_bottom_sheet);

					if (sheet != null) {
						BottomSheetBehavior.from(sheet)
							.setState(BottomSheetBehavior.STATE_EXPANDED);
					}
				}
			});

		// MENU FOLDER
		view.findViewById(R.id.menu_folder).setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					stopTTS();
					startActivity(new Intent(MainActivity.this, AudioPlayerActivity.class));
					dialog.dismiss();
				}
			});

		// MENU SAVE
		view.findViewById(R.id.menu_save).setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {

					if (!checkStoragePermission()) {
						requestStoragePermission();
					} else {
						dialog.dismiss();

						String text = editText.getText().toString();
						if (!text.isEmpty()) {
							stopTTS();
							isSaving = true;
							saveTtsInternal(text);
						}
					}
				}
			});

		// MENU SETTINGS
		view.findViewById(R.id.menu_settings).setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					stopTTS();
					startActivity(new Intent(MainActivity.this, SettingsActivity.class));
					dialog.dismiss();
				}
			});

		dialog.show();
	}

	private void stopTTS() {
		if (tts != null && ttsReady) {
			tts.stop();
			pendingUtterances = 0;
			isSpeaking = false;
			speakBtn.setImageResource(R.drawable.ic_speaker);
		}
	}

	@Override
	protected void onResume() {
		super.onResume();
		loadPreferences(); // reload value dari SharedPreferences
		checkTTS();
	}

	private void checkTTS() {
    	if (GoogleTTSChecker.isInstalled(MainActivity.this)) {

			long versionCode = GoogleTTSChecker.getVersionCode(MainActivity.this);

			if (!GoogleTTSChecker.isUpToDate(MainActivity.this)) {

				showTTSDialog(
					"Pembaruan Google TTS",
					"Versi layanan suara Anda perlu diperbarui.\n"+
					"Pembaruan ini menghadirkan peningkatan kualitas dan stabilitas.\n\n" +
					"Versi saat ini: " + versionCode,
					true
				);

			}

		} else {

			showTTSDialog(
				"Belum Install",
				"Layanan suara belum tersedia di perangkat ini.\n" +
				"Instal untuk mengaktifkan fitur pembacaan suara secara optimal.",
				true
			);
		}
	}

	private void startVoiceInput() {

		stopTTS();

		if (!checkMicPermission()) return;

		Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
		intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
						RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
		intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID");
		intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Silakan bicara");

		try {
			startActivityForResult(intent, REQ_SPEECH);
		} catch (Exception e) {
			showToast(getString(R.string.mic_not_available));
		}
	}

	@Override
	protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    	super.onActivityResult(requestCode, resultCode, data);

    	if (requestCode != REQ_SPEECH || resultCode != RESULT_OK || data == null) return;

    	ArrayList<String> result =
			data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);

    	if (result != null && !result.isEmpty()) {
        	editText.setText(result.get(0));
        	editText.setSelection(editText.getText().length()); // 🔥 cursor di akhir
    	}
	}

	private void saveTtsInternal(String text) {

		if (!ttsReady || tts == null) return;

		text = cleanTextForTtsSafe(text);

		float rate = Float.parseFloat(
			prefs.getString(KEY_RATE, "1.0")
		);

		estimatedTotalBytes = estimateTotalBytes(text, rate);

		File dir = new File(
			getExternalFilesDir(android.os.Environment.DIRECTORY_MUSIC),
			"tts_temp"
		);

		if (!dir.exists() && !dir.mkdirs()) {
			showToast("Folder tidak bisa di buat!");
			return;
		}

		Locale selectedLocale = localeList.get(language.getSelectedItemPosition());

		String lang = selectedLocale.getDisplayLanguage();
		String country = selectedLocale.getDisplayCountry();

		// 🔥 fallback aman
		String name;

		if (lang != null && !lang.trim().isEmpty()) {
			name = lang;
		} else if (country != null && !country.trim().isEmpty()) {
			name = country;
		} else {
			name = selectedLocale.getLanguage(); // ar, en, id
		}

		// 🔥 normalize nama file
		name = name.replaceAll("\\s+", "_")
			.replaceAll("[^a-zA-Z0-9_]", "")
			.toLowerCase(Locale.ROOT);

		// 🔥 kapital huruf pertama (lebih aman)
		if (!name.isEmpty()) {
			char first = Character.toUpperCase(name.charAt(0));
			name = first + name.substring(1);
		}
		// nama file random
		String random = randomName(8);
		String fileName = name + "_" + random + ".wav";

		File checkFile = new File(dir, fileName);
		tempTtsFile = checkFile;

		Bundle params = new Bundle();
		params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID,
			UTTERANCE_SAVE
		);

		tts.synthesizeToFile(
			text,
			params,
			tempTtsFile,
			UTTERANCE_SAVE
		);

	}

	private void exportToPublicMusic(File source) {

		if (source == null || !source.exists()) {
			showToast("File audio tidak ditemukan.");
			return;
		}

		ContentValues values = new ContentValues();
		values.put(MediaStore.MediaColumns.DISPLAY_NAME, source.getName());
		values.put(MediaStore.MediaColumns.MIME_TYPE, "audio/wav");
		values.put(MediaStore.MediaColumns.RELATIVE_PATH,
				   Environment.DIRECTORY_MUSIC + "/audioTTS/");

		Uri uri = getContentResolver().insert(
			MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values);

		if (uri == null) {
			showToast("Tidak bisa memindahkan audio.");
			return;
		}

		InputStream in = null;
		OutputStream out = null;

		try {
			in = new FileInputStream(source);
			out = getContentResolver().openOutputStream(uri);

			if (out == null) {
				showToast("Gagal membuka output stream");
				return;
			}

			byte[] buf = new byte[4096];
			int len;
			while ((len = in.read(buf)) > 0) {
				out.write(buf, 0, len);
			}

		} catch (IOException e) {
			getContentResolver().delete(uri, null, null);
			showToast("Gagal menyalin audio.");
			return;

		} finally {
			try {
				if (in != null) in.close();
			} catch (IOException ignored) {}

			try {
				if (out != null) out.close();
			} catch (IOException ignored) {}
		}

		// hapus file temp
		if (source.exists()) {
			source.delete();
		}

		String fileName = source.getName();
		int dotIndex = fileName.lastIndexOf('.');
		if (dotIndex > 0) {
			fileName = fileName.substring(0, dotIndex);
		}

		showSnackBar("File audio: " + fileName, new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					startActivity(new Intent(MainActivity.this, AudioPlayerActivity.class));
				}
			});
	}

	private String randomName(int length) {
		String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
		StringBuilder sb = new StringBuilder();
		java.util.Random rnd = new java.util.Random();

		for (int i = 0; i < length; i++) {
			sb.append(chars.charAt(rnd.nextInt(chars.length())));
		}

		return sb.toString();
	}

	private void showToast(String message) {
		android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show();
	}

	private void showSnackBar(String message, View.OnClickListener click) {

		Snackbar snackBar = Snackbar.make(
			findViewById(R.id.coordinatorLayout),
			message,
			Snackbar.LENGTH_LONG
		);

		// 🔥 behavior swipe
		BaseTransientBottomBar.Behavior behavior = new BaseTransientBottomBar.Behavior();
		behavior.setSwipeDirection(SwipeDismissBehavior.SWIPE_DIRECTION_ANY);
		snackBar.setBehavior(behavior);

		View view = snackBar.getView();

		// ❌ jangan pakai setClickable(true)

		// style
		view.setBackground(ContextCompat.getDrawable(this, R.drawable.design_snackbar));
		view.setElevation(12f);

		// padding
		int hPad = (int) (16 * getResources().getDisplayMetrics().density);
		int vPad = (int) (5 * getResources().getDisplayMetrics().density);
		view.setPadding(hPad, vPad, hPad, vPad);

		// margin
		CoordinatorLayout.LayoutParams params =
			(CoordinatorLayout.LayoutParams) view.getLayoutParams();

		int margin = (int) (16 * getResources().getDisplayMetrics().density);
		params.setMargins(margin, 0, margin, margin);
		params.gravity = Gravity.BOTTOM;

		view.setLayoutParams(params);

		// text
		TextView text = view.findViewById(com.google.android.material.R.id.snackbar_text);
		if (text != null) {
			text.setTextColor(Color.WHITE);
			text.setTextSize(14);
			text.setMaxLines(3);
		}

		// action
		if (click != null) {
			snackBar.setAction("BUKA", click);
			snackBar.setActionTextColor(ContextCompat.getColor(this, R.color.colorPrimary));
		}

		snackBar.show();
	}

	private long estimateTotalBytes(String text, float speechRate) {

		if (text == null || text.trim().isEmpty()) return 1;

		int words = text.trim().split("\\s+").length;

		float baseWpm = 130f; // lebih realistis
		float actualWpm = baseWpm * speechRate;

		float durationSec = (words / actualWpm) * 60f;

		return (long)(
			durationSec *
			synthSampleRate *
			2 *
			synthChannels
			);
	}

	private void showSaveProgressDialog() {

		View view = getLayoutInflater().inflate(
			R.layout.bottom_sheet_save_progress,
			null
		);

		saveProgressBar = view.findViewById(R.id.saveProgressBar);
		saveProgressBar.setIndicator(LoadingView.BallClipRotateMultipleIndicator.class);

		saveProgressText = view.findViewById(R.id.saveProgressText);

		saveDialog = new BottomSheetDialog(this);
		saveDialog.setContentView(view);
		saveDialog.setCancelable(false);

		saveDialog.show();
	}

	private void updateSaveProgress(final int progress) {

		runOnUiThread(new Runnable() {
				@Override
				public void run() {

					if (saveProgressText != null) {
						saveProgressText.setText(
							getString(R.string.saving_progress, progress)
						);
					}
				}
			});
	}

	private void hideSaveProgressDialog() {
		if (saveDialog != null && saveDialog.isShowing()) {
			saveDialog.dismiss();
		}
	}

	private void showLoading(String message) {

		if (isFinishing()) return;

		View view = getLayoutInflater().from(this).inflate(R.layout.alert_dialog_loading, null);

		((LoadingView) view.findViewById(R.id.progress)).setIndicator(LoadingView.BallClipRotateMultipleIndicator.class);

		((TextView) view.findViewById(R.id.txtMessage)).setText(message);

		loadingDialog = new AlertDialog.Builder(this)
            .setView(view)
            .setCancelable(false)
            .create();

		loadingDialog.show();

		Window window = loadingDialog.getWindow();
		if (window != null) {
			window.setBackgroundDrawableResource(R.drawable.design_alert_dialog);
		}
	}

	private void hideLoading() {
		if (loadingDialog != null && loadingDialog.isShowing()) {
			loadingDialog.dismiss();
		}
	}

	private boolean isVolumeZero() {
		android.media.AudioManager audioManager =
			(android.media.AudioManager) getSystemService(AUDIO_SERVICE);

		if (audioManager == null) return false;

		int volume = audioManager.getStreamVolume(android.media.AudioManager.STREAM_MUSIC);
		return volume == 0;
	}

	private AlertDialog ttsDialog;

	private void showTTSDialog(String titleText, String messageText, final boolean showUpdate) {

		LinearLayout root = new LinearLayout(this);
		root.setOrientation(LinearLayout.VERTICAL);
		root.setPadding(60, 70, 60, 40);
		root.setGravity(Gravity.CENTER_HORIZONTAL);

		TextView title = new TextView(this);
		title.setText(titleText);
		title.setTextSize(18);
		title.setTypeface(null, Typeface.BOLD);
		title.setGravity(Gravity.CENTER);
		title.setPadding(0, 0, 0, 20);

		TextView message = new TextView(this);
		message.setText(messageText);
		message.setTextSize(14);
		message.setGravity(Gravity.CENTER);
		message.setPadding(0, 0, 0, 30);

		// 🔥 Material Button
		MaterialButton actionButton = new MaterialButton(this);
		actionButton.setText(showUpdate ? "Update" : "OK");
		actionButton.setAllCaps(false);

		actionButton.setCornerRadius(20);
		actionButton.setElevation(6f);

		actionButton.setBackgroundColor(
			ContextCompat.getColor(this, R.color.colorPrimary)
		);
		actionButton.setTextColor(Color.WHITE);

		LinearLayout.LayoutParams params =
			new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        );
		params.topMargin = 10;
		actionButton.setLayoutParams(params);

		actionButton.setOnClickListener(new View.OnClickListener() {
				@Override
				public void onClick(View v) {
					if (showUpdate) {
						try {
							Intent intent = new Intent(Intent.ACTION_VIEW);
							intent.setData(Uri.parse("market://details?id=com.google.android.tts"));
							startActivity(intent);
						} catch (Exception e) {
							e.printStackTrace();
						}
					}
					ttsDialog.dismiss();
				}

			});

		root.addView(title);
		root.addView(message);
		root.addView(actionButton);

		ttsDialog = new AlertDialog.Builder(this)
			.setView(root)
			.setCancelable(false)
			.create();

		ttsDialog.show();

		if (ttsDialog.getWindow() != null) {
			ttsDialog.getWindow().setBackgroundDrawableResource(
				R.drawable.design_alert_dialog
			);
		}
	}

	@Override
	public void onPointerCaptureChanged(boolean hasCapture) {}

	// fungsi ini terhubung dengan xml imagebutton delete
	// jangan di hapus nanti error.
	// android:onClick="deleteText"/>
	public void deleteText(View v) {
		Editable text = editText.getText();
		if (text != null && text.length() > 0) {
			text.clear();
		}
	}

	public void pasteText(View v) {
		ClipboardManager clipboard =
			(ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);

		if (clipboard != null && clipboard.hasPrimaryClip()) {

			ClipData clipData = clipboard.getPrimaryClip();

			if (clipData != null && clipData.getItemCount() > 0) {

				ClipData.Item item = clipData.getItemAt(0);
				CharSequence pastedText = item.coerceToText(this);

				if (pastedText != null) {
					editText.setText(pastedText.toString());
				} else {
					showToast("Clipboard tidak berisi teks");
				}

			} else {
				showToast("Clipboard kosong");
			}

		} else {
			showToast("Tidak ada data di clipboard");
		}
	}
}
