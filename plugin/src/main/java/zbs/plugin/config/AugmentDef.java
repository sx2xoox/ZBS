package zbs.plugin.config;

import zbs.core.augment.Augment;

/** 카드에 적힐 이름과 설명. 설명의 수치는 이미 채워져 있다. */
public record AugmentDef(Augment augment, String name, String effect) {
}
