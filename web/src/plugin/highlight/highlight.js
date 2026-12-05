import hljs from "highlight.js";

const vueHighlightJS = {
  install(app) {
    app.directive("highlightjs", {
      // Vue 3 中使用 mounted 替代 bind
      mounted(el, binding) {
        // on first mount, highlight all targets
        const targets = el.querySelectorAll("code");
        for (let i = 0; i < targets.length; i += 1) {
          const target = targets[i];

          if (typeof binding.value === "string") {
            target.textContent = binding.value;
          }

          hljs.highlightBlock(target); // Vue 3 中使用 highlightElement 替代 highlightBlock

          const linesLength = target.innerHTML.split(/[\n]/).length;
          let linesNum = '<ul aria-hidden="true" class="line-numbers-rows">';
          for (let index = 0; index < linesLength - 1; index++) {
            linesNum = linesNum + "<li>" + (index + 1) + "</li>";
          }
          linesNum += "</ul>";
          target.parentNode.innerHTML = target.parentNode.innerHTML + linesNum;
        }
      },

      // Vue 3 中使用 updated 替代 componentUpdated
      updated(el, binding) {
        const targets = el.querySelectorAll("code");
        for (let i = 0; i < targets.length; i += 1) {
          const target = targets[i];
          if (typeof binding.value === "string") {
            target.textContent = binding.value;
            hljs.highlightBlock(target); // 使用 highlightElement

            const linesLength = target.innerHTML.split(/[\n]/).length;
            let linesNum = '<ul aria-hidden="true" class="line-numbers-rows">';
            for (let index = 0; index < linesLength - 1; index++) {
              linesNum = linesNum + "<li>" + (index + 1) + "</li>";
            }
            linesNum += "</ul>";
            target.parentNode.innerHTML =
              target.parentNode.innerHTML + linesNum;
          }
        }
      },
    });
  },
};

export default vueHighlightJS;
