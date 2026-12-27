package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Locale;

public class EditorActivity extends EditorBase {
	private static final String KEY_URI = "video_uri";

	private static final String KEY_POSITION = "video_position";

	private static final String KEY_WIDTH = "project_width";

	private static final String KEY_HEIGHT = "project_height";

	private static final String KEY_EFFECT = "effect_name";

	private FrameLayout previewFrame, previewStage;

	private TextView formatLabel;

	private LinearLayout editorToolsPanel;
	private TextView libraryButton;

	private int projectWidth = 1920;

	private int projectHeight = 1080;

	private String projectId;
	private boolean canSave = true;

	@Override
	protected void onCreate(Bundle state) {
		super.onCreate(state);
		projectWidth = getIntent().getIntExtra("width", 1920);
		projectHeight = getIntent().getIntExtra("height", 1080);
		if (state != null) {
			projectWidth = state.getInt(KEY_WIDTH, projectWidth);
			projectHeight = state.getInt(KEY_HEIGHT, projectHeight);
		}
		if (projectWidth <= 0 || projectHeight <= 0) {
			projectWidth = 1920;
			projectHeight = 1080;
		}
		projectId = getIntent().getStringExtra("id");
		JSONObject saved = null;
		if (projectId != null) {
			try {
				saved = ProjectSession.load(this, projectId);
			} catch (Exception e) {
				canSave = false; // não sobrescreve um arquivo que não abriu
				message("Não foi possível abrir a edição salva.");
			}
		}
		if (saved != null && state == null) {
			projectWidth = saved.optInt("width", projectWidth);
			projectHeight = saved.optInt("height", projectHeight);
		}
		createEditor();
		if (state == null) {
			if (saved != null) restoreProject(saved);
			return;
		}

		restoreEffect(state.getString(KEY_EFFECT));
		ArrayList<String> oldLayers = state.getStringArrayList("layers");
		ArrayList<Integer> oldDurations = state.getIntegerArrayList("durations");
		if (oldLayers != null && oldDurations != null) {
			layers.addAll(oldLayers);
			durations.addAll(oldDurations);
			currentLayer = state.getInt("layer");
			timelineSeekBar.setLayers(layers, durations, currentLayer);
		}
		String uri = state.getString(KEY_URI);
		if (uri != null) {
			loadVideo(Uri.parse(uri), state.getInt(KEY_POSITION, 0), false);
		}
	}

	@Override
	protected void onSaveInstanceState(Bundle outState) {
		super.onSaveInstanceState(outState);
		outState.putInt(KEY_WIDTH, projectWidth);
		outState.putInt(KEY_HEIGHT, projectHeight);
		outState.putString(KEY_EFFECT, selectedEffectName);
		outState.putStringArrayList("layers", layers);
		outState.putIntegerArrayList("durations", durations);
		outState.putInt("layer", currentLayer);
		if (videoUri != null) {
			outState.putString(KEY_URI, videoUri.toString());
			outState.putInt(KEY_POSITION, savedPosition);
		}
	}

	private void restoreClip(String uri, JSONObject item) {
		Adjustments a = Adjustments.of(uri);
		a.in = item.optInt("in", a.in);
		a.out = item.optInt("out", a.out);
		a.offset = item.optInt("offset", a.offset);
		a.motion = item.has("motion") ? item.optString("motion") : null;
	}

	private void restoreProject(JSONObject data) {
		try {
			JSONArray list = data.getJSONArray("layers");
			for (int i = 0; i < list.length(); i++) {
				JSONObject item = list.getJSONObject(i);
				String uri = item.getString("uri");
				layers.add(uri);
				durations.add(item.getInt("duration"));
				restoreClip(uri, item);
				if (item.has("effect")) clipEffects.put(uri, item.getString("effect"));
				if (item.has("transform")) {
					TransformPanel.load(uri, item.getJSONObject("transform"));
				}
			}
			if (layers.isEmpty()) return;
			currentLayer = Math.max(0, Math.min(data.optInt("layer"), layers.size() - 1));
			selectLayer(currentLayer);
		} catch (Exception e) {
			canSave = false;
			message("A edição salva está danificada.");
		}
	}

	private JSONObject snapshot() throws Exception {
		JSONArray list = new JSONArray();
		for (int i = 0; i < layers.size(); i++) {
			String uri = layers.get(i);
			JSONObject item = new JSONObject();
			item.put("uri", uri);
			item.put("duration", durations.get(i));
			item.putOpt("effect", clipEffects.get(uri));
			item.putOpt("transform", TransformPanel.save(uri));
			Adjustments a = Adjustments.of(uri);
			item.put("in", a.in).put("out", a.out).put("offset", a.offset).putOpt("motion", a.motion);
			list.put(item);
		}
		JSONObject data = new JSONObject();
		data.put("width", projectWidth);
		data.put("height", projectHeight);
		data.put("layers", list);
		return data;
	}

	private void saveProject() {
		if (projectId == null || !canSave) return;
		try {
			ProjectSession.save(this, projectId, snapshot().put("layer", currentLayer));
		} catch (Exception e) {
			message("Erro ao salvar o projeto: " + e.getMessage());
		}
	}

	private final EditHistory history = new EditHistory();

	private final Runnable recorder = new Runnable() {
		@Override
		public void run() {
			record();
			handler.postDelayed(this, 500);
		}
	};

	private void record() {
		if (durations.contains(0)) return; // vídeo ainda carregando
		try {
			history.record(snapshot().toString());
		} catch (Exception e) {
			message("Não foi possível guardar o histórico.");
		}
	}

	private void step(boolean redo) {
		record();
		String state = redo ? history.redo() : history.undo();
		if (state == null) {
			message(redo ? "Nada para refazer." : "Nada para desfazer.");
			return;
		}
		try {
			JSONObject data = new JSONObject(state);
			JSONArray list = data.getJSONArray("layers");
			ArrayList<String> before = new ArrayList<>(layers);
			String open = videoUri == null ? null : videoUri.toString();
			for (String uri : before) {
				clipEffects.remove(uri);
				TransformPanel.clear(uri);
			}
			pauseVideo();
			layers.clear();
			durations.clear();
			for (int i = 0; i < list.length(); i++) {
				JSONObject item = list.getJSONObject(i);
				String uri = item.getString("uri");
				layers.add(uri);
				durations.add(item.getInt("duration"));
				restoreClip(uri, item);
				if (item.has("effect")) clipEffects.put(uri, item.getString("effect"));
				if (item.has("transform")) TransformPanel.load(uri, item.getJSONObject("transform"));
			}
			projectWidth = data.getInt("width");
			projectHeight = data.getInt("height");
			formatLabel.setText("After Beto  •  " + getFormatText());
			updateCanvasSize();
			if (layers.isEmpty()) {
				currentLayer = 0;
				resetPlayer();
				timelineSeekBar.setLayers(layers, durations, 0);
				showPanel(null);
			} else if (layers.equals(before) && open != null) {
				timelineSeekBar.setLayers(layers, durations, currentLayer);
				transformPanel.setClip(open);
				refreshEffect();
			} else {
				int same = layers.indexOf(open);
				selectLayer(same >= 0 ? same : Math.min(currentLayer, layers.size() - 1));
			}
		} catch (Exception e) {
			message("Não foi possível voltar essa edição.");
		}
	}

	@Override
	protected void onResume() {
		super.onResume();
		handler.post(recorder);
	}

	@Override
	protected void onPause() {
		handler.removeCallbacks(recorder);
		super.onPause();
		saveProject();
	}

	@Override
	public boolean dispatchKeyEvent(android.view.KeyEvent e) {
		if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) {
			int key = e.getKeyCode();
			if (key == android.view.KeyEvent.KEYCODE_Z && e.isCtrlPressed()) {
				step(e.isShiftPressed());
				return true;
			}
			if (key == android.view.KeyEvent.KEYCODE_Y && e.isCtrlPressed()) {
				step(true);
				return true;
			}
			if (key == android.view.KeyEvent.KEYCODE_SPACE && videoLoaded) {
				if (videoView.isPlaying()) pauseVideo();
				else playVideo();
				return true;
			}
			if (key == android.view.KeyEvent.KEYCODE_DPAD_LEFT && videoLoaded) {
				jump(Math.max(0, savedPosition - 1000));
				return true;
			}
			if (key == android.view.KeyEvent.KEYCODE_DPAD_RIGHT && videoLoaded) {
				jump(Math.min(videoDuration, savedPosition + 1000));
				return true;
			}
			if (key == android.view.KeyEvent.KEYCODE_FORWARD_DEL) {
				removeLayer();
				return true;
			}
		}
		return super.dispatchKeyEvent(e);
	}

	private int dp(float value) {
		return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
	}

	private GradientDrawable rounded(int color) {
		GradientDrawable drawable = new GradientDrawable();
		drawable.setColor(color);
		drawable.setCornerRadius(dp(6));
		return drawable;
	}

	private void createEditor() {
		LinearLayout root = box(true, EditorSettings.color(this, EditorSettings.BG));
		root.setFitsSystemWindows(true);

		LinearLayout top = box(false, EditorSettings.color(this, EditorSettings.PANEL));
		top.addView(tool("←", v -> finish()), cell(48, -1, 0));
		formatLabel = label("After Beto  •  " + getFormatText(), 13);
		top.addView(formatLabel, cell(0, -1, 1));
		top.addView(tool("🗑", v -> removeLayer()), cell(48, -1, 0));
		top.addView(tool("⋯", v -> showMenu()), cell(48, -1, 0));
		root.addView(top, cell(-1, 48, 0));

		LinearLayout middle = box(false, EditorSettings.color(this, EditorSettings.BG));
		previewStage = new FrameLayout(this);
		previewFrame = new FrameLayout(this);
		previewFrame.setBackgroundColor(Color.BLACK);
		previewStage.addView(previewFrame,
				new FrameLayout.LayoutParams(dp(1), dp(1), Gravity.CENTER));
		videoView = new BetoVideoView(this);
		videoView.setVisibility(View.GONE);
		previewFrame.addView(videoView,
				new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
		effectOverlay = new View(this);
		previewFrame.addView(effectOverlay, new FrameLayout.LayoutParams(-1, -1));

		View grid = new View(this) {
			@Override
			protected void onDraw(Canvas canvas) {
				Paint paint = new Paint();
				paint.setColor(0x88FFFFFF);
				for (int i = 1; i < 3; i++) {
					float x = getWidth() * i / 3f;
					float y = getHeight() * i / 3f;
					canvas.drawLine(x, 0, x, getHeight(), paint);
					canvas.drawLine(0, y, getWidth(), y, paint);
				}
			}
		};
		grid.setVisibility(View.GONE);
		previewFrame.addView(grid, new FrameLayout.LayoutParams(-1, -1));
		placeholder = label("Toque em + para importar um vídeo", 14);
		previewFrame.addView(placeholder, new FrameLayout.LayoutParams(-1, -1));
		previewStage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
			if (r - l != or - ol || b - t != ob - ot) v.post(this::updateCanvasSize);
		});
		middle.addView(previewStage, cell(0, -1, 1));

		LinearLayout side = box(true, Color.BLACK);
		side.addView(tool("◩", v -> showFormatDialog()), cell(-1, 0, 1));
		side.addView(tool("▦", v -> grid.setVisibility(
				grid.getVisibility() == View.GONE ? View.VISIBLE : View.GONE)),
				cell(-1, 0, 1));
		side.addView(tool("◆", v -> showEffects()), cell(-1, 0, 1));
		TextView add = tool("+", v -> openVideoPicker());
		add.setTextSize(28);
		add.setTextColor(EditorSettings.color(this, EditorSettings.ACCENT));
		side.addView(add, cell(-1, 0, 1));
		middle.addView(side, cell(48, -1, 0));

		boolean landscape = getResources().getConfiguration().orientation
				== Configuration.ORIENTATION_LANDSCAPE;
		if (landscape) {
			int height = Math.max(dp(180),
					(int) (getResources().getDisplayMetrics().heightPixels * 0.6f));
			root.addView(middle, new LinearLayout.LayoutParams(-1, height));
		} else {
			root.addView(middle, cell(-1, 0, 1));
		}

		LinearLayout transport = box(false, Color.BLACK);
		playButton = tool("▶", v -> {
			if (videoLoaded && videoView.isPlaying()) pauseVideo();
			else playVideo();
		});
		TextView first = tool("|‹", v -> seekGlobal(0));
		TextView last = tool("›|", v -> seekGlobal(total()));
		for (TextView t : new TextView[]{tool("↶", v -> step(false)), tool("↷", v -> step(true)), first, playButton,
				last, tool("⛶", v -> showFormatDialog())}) {
			t.setTextColor(EditorSettings.color(this, EditorSettings.ACCENT));
			t.setTextSize(13);
			transport.addView(t, cell(40, 34, 0));
		}
		transport.setGravity(Gravity.CENTER);
		root.addView(transport, cell(-1, 40, 0));

		LinearLayout timeline = box(true, Color.BLACK);
		timeLabel = label("00:00 / 00:00", 11);
		timeline.addView(timeLabel);
		timelineSeekBar = new TimelineView(this, new TimelineView.Listener() {
			@Override
			public void onSeek(int position) {
				seekGlobal(position);
			}

			@Override
			public void onTrim(int layer, int time, int mode) {
				trimAt(time, mode);
			}

			@Override
			public void onSelect(int layer) {
				// Toque no vazio: tira a seleção sem mexer na reprodução.
				if (layer < 0) {
					showPanel(null);
					return;
				}
				showPanel(editorToolsPanel);
				// Não recarrega o clipe que já está aberto.
				if (layer != currentLayer || !videoLoaded) selectLayer(layer);
			}
		});
		timeline.addView(timelineSeekBar, cell(-1, -2, 0));
		clipLabel = label("Nenhum vídeo importado", 10);
		clipLabel.setBackgroundColor(Color.rgb(60, 63, 82));
		timeline.addView(clipLabel, cell(-1, 30, 0));
		root.addView(timeline, cell(-1, -2, 0));

		// Painel inferior de ferramentas.
		editorToolsPanel = box(true, EditorSettings.color(this, EditorSettings.PANEL));
		editorToolsPanel.setPadding(dp(5), dp(5), dp(5), dp(5));
		LinearLayout panel = editorToolsPanel;
		addRow(panel,
				tool("◔\nVelocidade", v -> adjust(AdjustPanel.SPEED)),
				tool("⌈|\nInício", v -> cut(0)),
				tool("][\nDividir", v -> cut(1)),
				tool("|⌉\nFim", v -> cut(2)),
				tool("🔇\nMudo", v -> toggleMute()));
		addRow(panel,
				tool("◑\nCor e preenchimento", v -> adjust(AdjustPanel.FILL)),
				tool("≋\nOpacidade", v -> adjust(AdjustPanel.OPACITY)));
		addRow(panel,
				tool("✥\nMover e transformar", v -> openTransform()),
				libraryButton = tool("Biblioteca", v -> openPinterestLibrary()),
				tool("✳\nEfeitos", v -> showEffects()));
		root.addView(panel, cell(-1, -2, 0));
		Icons.apply(root);
		libraryButton.setTextSize(10);
		libraryButton.setPadding(0, dp(14), 0, 0);
		libraryButton.setCompoundDrawables(null, pinterest(), null, null);
		transformPanel = new TransformPanel(this, videoView,
				() -> showPanel(editorToolsPanel),
				() -> videoView.isPlaying() ? videoView.getCurrentPosition() : savedPosition,
				effectOverlay);
		transformPanel.setBackgroundColor(EditorSettings.color(this, EditorSettings.PANEL));
		root.addView(transformPanel, cell(-1, 220, 0));
		showPanel(null);
		if (landscape) {
			ScrollView page = new ScrollView(this);
			page.setFitsSystemWindows(true);
			root.setFitsSystemWindows(false);
			page.addView(root, new FrameLayout.LayoutParams(-1, -2));
			setContentView(page);
		} else {
			setContentView(root);
		}
	}

	private android.graphics.drawable.Drawable pinterest() {
		android.graphics.drawable.Drawable d = getDrawable(R.drawable.ic_pinterest).mutate();
		d.setTint(libraryButton.getCurrentTextColor());
		d.setBounds(0, 0, dp(24), dp(24));
		return d;
	}

	private void showPanel(View panel) {
		for (View v : new View[]{editorToolsPanel, transformPanel}) {
			v.setVisibility(v == panel ? View.VISIBLE : View.GONE);
		}
	}

	private void showMenu() {
		new AlertDialog.Builder(this)
				.setItems(new String[]{"Composição (proporção)", "Configurações",
						"Exportar (em breve)"}, (d, i) -> {
					if (i == 0) showFormatDialog();
					else if (i == 1) EditorSettings.show(this, this::refreshEffect);
					else message("Exportação ainda não disponível.");
				})
				.show();
	}

	private void openTransform() {
		if (!videoLoaded) {
			message("Importe um vídeo primeiro.");
			return;
		}
		showPanel(transformPanel);
	}

	private void openPinterestLibrary() {
		startActivity(new Intent(this, PinterestLibraryActivity.class));
	}

	private LinearLayout box(boolean vertical, int color) {
		LinearLayout layout = new LinearLayout(this);
		layout.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
		layout.setBackgroundColor(color);
		return layout;
	}

	private LinearLayout.LayoutParams cell(int width, int height, float weight) {
		return new LinearLayout.LayoutParams(width > 0 ? dp(width) : width,
				height > 0 ? dp(height) : height, weight);
	}

	private TextView label(String text, int size) {
		TextView view = new TextView(this);
		view.setText(text);
		view.setTextSize(size);
		view.setTextColor(Color.WHITE);
		view.setGravity(Gravity.CENTER);
		return view;
	}

	private TextView tool(String text, View.OnClickListener action) {
		TextView view = label(text, text.contains("\n") ? 10 : 18);
		view.setOnClickListener(action);
		return view;
	}

	private TextView soon(String text) {
		return tool(text, v -> message("Em breve."));
	}

	private void addRow(LinearLayout panel, TextView... items) {
		LinearLayout row = box(false, Color.TRANSPARENT);
		for (TextView item : items) {
			item.setBackground(rounded(EditorSettings.color(this, EditorSettings.BUTTON)));
			LinearLayout.LayoutParams params = cell(0, -1, 1);
			params.setMargins(dp(2), dp(2), dp(2), dp(2));
			row.addView(item, params);
		}
		panel.addView(row, cell(-1, 72, 0));
	}

	private void jump(int position) {
		if (videoLoaded) {
			seekTo(position);
			timelineSeekBar.setProgress(position);
			updateTimeLabel(position);
		}
	}

	private void toggleMute() {
		muted = !muted;
		applyVolume();
		message(muted ? "Som desligado." : "Som ligado.");
	}

	private void cut(int mode) {
		trimAt(videoView.getCurrentPosition(), mode);
	}

	private void trimAt(int time, int mode) {
		pauseVideo();
		if (videoLoaded && Clips.cut(layers, durations, currentLayer, time, mode)) {
			selectLayer(currentLayer);
		} else {
			message("Posicione o corte dentro do vídeo.");
		}
	}

	private void adjust(int mode) {
		if (!videoLoaded) {
			message("Importe um vídeo primeiro.");
			return;
		}
		AdjustPanel.show(this, videoView, mode);
	}

	private void showEffects() {
		new EffectsBrowser(this, fx -> {
			if (videoUri == null) { message("Selecione um clipe primeiro."); return; }
			Adjustments.of(videoUri.toString()).motion = fx.name();
			refreshEffect();
		}, preset -> {
			if (preset == null && videoUri != null) Adjustments.of(videoUri.toString()).motion = null;
			if (preset == null) clearEffect();
			else applyEffect(preset);
		}).show();
	}

	private void selectLayer(int index) {
		if (index < 0 || index >= layers.size()) return;
		currentLayer = index;
		timelineSeekBar.setLayers(layers, durations, index);
		loadVideo(Uri.parse(layers.get(index)), 0, false);
	}

	private void removeLayer() {
		if (layers.isEmpty()) return;
		layers.remove(currentLayer);
		durations.remove(currentLayer);
		if (layers.isEmpty()) {
			currentLayer = 0;
			resetPlayer();
			timelineSeekBar.setLayers(layers, durations, 0);
			showPanel(null);
		} else {
			selectLayer(Math.min(currentLayer, layers.size() - 1));
		}
	}

	private void showFormatDialog() {
		String[] names = {"Quadrado 1080 × 1080", "Horizontal 1920 × 1080",
				"Vertical 1080 × 1920", "Retrato 1080 × 1350",
				"Clássico 1440 × 1080", "Cinema 2560 × 1080"};
		int[][] sizes = {{1080, 1080}, {1920, 1080}, {1080, 1920},
				{1080, 1350}, {1440, 1080}, {2560, 1080}};
		new AlertDialog.Builder(this)
				.setTitle("Proporção do projeto")
				.setItems(names, (dialog, which) -> {
					projectWidth = sizes[which][0];
					projectHeight = sizes[which][1];
					formatLabel.setText("After Beto  •  " + getFormatText());
					updateCanvasSize();
					message("Proporção atualizada.");
				})
				.se
