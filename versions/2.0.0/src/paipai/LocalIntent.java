package paipai;

import java.util.regex.Pattern;

/** Bounded grammar for a single tree selected by the local user's crosshair. */
final class LocalIntent {
    private static final Pattern BEGIN = Pattern.compile(
        "^(?:假人|请你|请帮我|请|帮我去|帮我|麻烦你|你帮我|你去|你|给我|帮忙|去|让他|让你|先){0,3}"
        +"(?:等到|等着|等待|等一下|等|守着|看着)?(?:这棵|这颗|这株|这|那棵|一棵|小)?"
        +"(?:橡木|橡|金合欢|红|红树|深色橡|白桦|云杉|樱花|杜鹃|丛林|绯红|诡异|小)?(?:树苗|树|竹子|竹笋|菌类|菌|繁殖体|巨型菌|小树)的?"
        +"(?:长大|长成|成长|生长|成熟|长好|长起来|长出来)(?:了|后|再|然后|之后|以后|就|时|的时候|等它|让后|帮我|把它|把树干|把树|将它|把这棵树|去|你|自动|给我|给它|把木头|把这颗树)*+"
        +"(?:砍伐|砍树|砍下|砍|采伐|伐木|伐|收割|收获)");
    private static final Pattern END=Pattern.compile("^(?:掉这棵树|掉它|掉落物|掉落|掉|倒|下|树|木头|来|它们|它|了|好|光|干净|完|并且|并|再|然后|顺便|最后|也|把|将|所有|附近|的|物品|东西|木材|原木|树苗|苹果|都|全部|全|帮我|给我|收集|捡|拾取|收好|走|上|起来|起|一下|吧|回来|回去|放进背包|装进背包)*+$");
    static boolean isTree(String raw){
        if(raw.length()>110||raw.contains("?")||raw.contains("？"))return false;
        String s=raw.replaceAll("[\\p{P}\\p{Z}\\s]","");
        if(s.matches("(?:帮我|请|你|开始|自动|帮忙)?(?:伐木|砍树|砍竹子|收竹子|砍这棵树|砍掉这棵树|等树长大再砍|砍树并收集掉落物|砍树捡掉落物)"))return true;
        var m=BEGIN.matcher(s);
        return m.find()&&END.matcher(s.substring(m.end())).matches();
    }
}
