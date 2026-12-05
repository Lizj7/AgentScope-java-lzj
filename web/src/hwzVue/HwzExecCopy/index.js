export function nodeCopy(node) {
  const range = document.createRange();
  range.selectNodeContents(node);
  const z = document.getSelection();
  z.removeAllRanges();
  z.addRange(range);
  document.execCommand("Copy");
  z.removeAllRanges();
}

export function strCopy(text = "") {
  let target = document.getElementById("zh-exec-copy");
  if (!target) {
    target = document.createElement("textarea");
    target.style.position = "absolute";
    target.style.left = "-9999px";
    target.style.top = "0";
    target.style.zIndex = "-1";
    target.id = "zh-exec-copy";
    document.body.appendChild(target);
  }
  target.textContent = text;
  target.focus();
  target.select();
  document.execCommand("Copy");
}

export function execCopy(textOrNode) {
  if (textOrNode.nodeType) {
    //node
    nodeCopy(textOrNode);
  } else {
    // string
    strCopy(textOrNode);
  }
}
