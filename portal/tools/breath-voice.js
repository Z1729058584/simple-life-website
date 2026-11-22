/* Fixed phrases only. Never selects remote synthesis voices or accepts user text. */
(function () {
  'use strict';
  window.createBreathVoice = function (button) {
    // No persisted voice preference exists in this version; a manual toggle remains
    // effective for this page session, including stop/start of a practice.
    var synth = window.speechSynthesis, enabled = true, active = false, last = '';
    function cancel() { if (synth) try { synth.cancel(); } catch (_) {} }
    function localVoice() {
      if (!synth) return null;
      return synth.getVoices().find(function (v) { return v.localService === true && /^zh([_-]|$)/i.test(v.lang); });
    }
    function label() {
      button.textContent = enabled ? '语音提示：开' : '语音提示：关';
      button.setAttribute('aria-pressed', enabled ? 'true' : 'false');
      button.title = '仅使用本机中文语音；不可用时保留文字提示';
    }
    button.addEventListener('click', function () {
      enabled = !enabled; cancel(); last = ''; label();
      if (enabled && !localVoice()) button.textContent = '无本机中文语音 · 文字提示';
    });
    document.addEventListener('visibilitychange', function () { if (document.hidden) stop(); });
    window.addEventListener('pagehide', stop);
    function stop() { active = false; last = ''; cancel(); }
    label();
    return {
      start: function () { cancel(); active = true; last = ''; },
      stop: stop,
      phase: function (phase) {
        if (phase !== '吸气' && phase !== '呼气') return;
        if (phase === last) return;
        last = phase; cancel();
        if (!enabled || !active || document.hidden) return;
        var voice = localVoice();
        if (!voice || !window.SpeechSynthesisUtterance) return;
        try {
          var utterance = new window.SpeechSynthesisUtterance(phase);
          utterance.voice = voice; utterance.lang = voice.lang; utterance.rate = 1;
          synth.speak(utterance);
        } catch (_) { cancel(); }
      }
    };
  };
})();
