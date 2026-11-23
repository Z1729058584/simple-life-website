/* Fixed same-origin phrases; no microphone, user text or external synthesis. */
(function () {
  'use strict';
  window.createBreathVoice = function (button, getPhase) {
    var enabled=true, active=false, current='吸气', last='', generation=0, failed=false;
    var clips={};
    if(window.Audio) ['吸气','呼气'].forEach(function (phase,i) {
      var audio=new window.Audio();audio.preload='none';
      audio.src='/tools/audio/'+(i?'exhale':'inhale')+'.wav';clips[phase]=audio;
    });
    function cancel() {
      generation++;
      Object.keys(clips).forEach(function (key) { clips[key].pause();try{clips[key].currentTime=0;}catch(_){} });
    }
    function label() {
      button.textContent=!enabled?'语音提示：关':failed?'语音未播放 · 关后重开重试':'语音提示：开';
      button.setAttribute('aria-pressed',enabled?'true':'false');
      button.title='固定本地吸气、呼气音频；开始练习后播放，可随时关闭';
    }
    function phase(value, force) {
      if(value!=='吸气'&&value!=='呼气')return;
      current=value;
      if(!active||!enabled||document.hidden)return;
      if(!force&&last===value)return;
      cancel();last=value;failed=false;
      var audio=clips[value],token=generation;
      if(!audio){failed=true;label();return;}
      try {
        var pending=audio.play();
        if(pending&&pending.catch)pending.catch(function(){if(token===generation){failed=true;label();}});
      } catch(_){failed=true;}
      label();
    }
    button.addEventListener('click',function(){
      enabled=!enabled;cancel();last='';failed=false;label();
      if(enabled&&active)phase(getPhase?getPhase():current,true);
    });
    function stop(){active=false;last='';cancel();}
    document.addEventListener('visibilitychange',function(){if(document.hidden)stop();});
    window.addEventListener('pagehide',stop);
    label();
    return {start:function(){cancel();active=true;last='';phase('吸气',true);},stop:stop,phase:phase};
  };
})();
