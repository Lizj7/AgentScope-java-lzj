package com.hzbank.risk.newsagent.config.sensitive;

import java.util.TreeSet;

/**
 * 敏感词节点，每个节点包含了以相同的2个字符开头的所有词
 *
 * @author yf014
 */
class SensitiveNode {

    /**
     * 头两个字符的mix，mix相同，两个字符相同
     */
    final int headTwoCharMix;

    /**
     * 所有以这两个字符开头的词表
     */
    final TreeSet<StringPointer> words = new TreeSet<>();

    /**
     * 下一个节点
     */
    SensitiveNode next;

    SensitiveNode(int headTwoCharMix) {
        this.headTwoCharMix = headTwoCharMix;
    }

    SensitiveNode(int headTwoCharMix, SensitiveNode parent) {
        this.headTwoCharMix = headTwoCharMix;
        parent.next = this;
    }

}

