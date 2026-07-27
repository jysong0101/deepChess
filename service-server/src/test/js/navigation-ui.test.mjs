import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";

const staticRoot = new URL("../../main/resources/static/", import.meta.url);

async function read(relativePath) {
    return readFile(new URL(relativePath, staticRoot), "utf8");
}

test("분석 보드와 보관함에 메인 페이지 직접 이동 링크가 있다", async () => {
    const [board, mypage] = await Promise.all([
        read("board.html"),
        read("mypage.html"),
    ]);
    const homeLink = /<a href="\/" class="site-home-link" aria-label="[^"]+">/;
    assert.match(board, homeLink);
    assert.match(mypage, homeLink);
    assert.doesNotMatch(board, /history\.back/);
    assert.doesNotMatch(mypage, /history\.back/);
});

test("공통 홈 버튼 스타일에 좁은 화면 대응이 있다", async () => {
    const css = await read("css/common-navigation.css");
    assert.match(css, /\.site-home-link/);
    assert.match(css, /@media \(max-width: 600px\)/);
    assert.match(css, /body\.has-site-home-link/);
});
