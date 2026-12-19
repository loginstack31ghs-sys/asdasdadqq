package com.sato;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Lantern;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * /sato komutu ile gerçek bloklardan oluşan, tamamen yürünebilir,
 * geniş giriş merdivenli, iç merdivenli, 4 kuleli, surlu ve kraliyet çatılı
 * ekstra detaylı orta boy ortaçağ şatosu inşa eder.
 */
public class SatoPlugin extends JavaPlugin implements CommandExecutor, TabCompleter {

    private record SavedBlock(World world, int x, int y, int z, BlockData oldData) {}

    private final Deque<List<SavedBlock>> history = new ArrayDeque<>();

    @Override
    public void onEnable() {
        PluginCommand cmd = getCommand("sato");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        getLogger().info("SatoPlugin (Spigot 1.21.11) aktif! /sato ile merdivenli şato kurabilirsin.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Bu komutu sadece oyuncular kullanabilir!");
            return true;
        }
        if (!player.hasPermission("sato.use")) {
            player.sendMessage(ChatColor.RED + "Bu komutu kullanmak için yetkin yok!");
            return true;
        }

        if (args.length > 0 && (args[0].equalsIgnoreCase("sil") || args[0].equalsIgnoreCase("geri") || args[0].equalsIgnoreCase("undo"))) {
            List<SavedBlock> last = history.pollLast();
            if (last == null) {
                player.sendMessage(ChatColor.YELLOW + "Geri alınacak bir şato yok!");
                return true;
            }
            for (int i = last.size() - 1; i >= 0; i--) {
                SavedBlock sb = last.get(i);
                sb.world().getBlockAt(sb.x(), sb.y(), sb.z()).setBlockData(sb.oldData(), false);
            }
            player.sendMessage(ChatColor.GREEN + "Son kurulan şato kaldırıldı ve eski zemin geri getirildi!");
            return true;
        }

        // Oyuncunun önüne doğru yerleştir (içinde sıkışmaması için +14 blok kuzeye/ileriye)
        Location pLoc = player.getLocation();
        World world = pLoc.getWorld();
        if (world == null) return true;

        int originX = pLoc.getBlockX();
        int originY = pLoc.getBlockY();
        int originZ = pLoc.getBlockZ() + 14;

        List<SavedBlock> snapshot = new ArrayList<>();
        buildCastle(world, originX, originY, originZ, snapshot);
        history.addLast(snapshot);
        if (history.size() > 3) {
            history.pollFirst();
        }

        world.playSound(pLoc, Sound.BLOCK_ANVIL_USE, 0.9f, 0.8f);
        player.sendMessage(ChatColor.GOLD + "✦ " + ChatColor.YELLOW + "Detaylı merdivenli şato kuruldu! "
                + ChatColor.GRAY + "(" + snapshot.size() + " blok, gerçek & kalıcı)");
        player.sendMessage(ChatColor.GRAY + "Geri almak için: " + ChatColor.WHITE + "/sato sil");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("kur", "sil");
        }
        return List.of();
    }

    /**
     * 21x21 tabanlı, 4 köşe kuleli, geniş ön merdivenli, avlu + iç saray + üst kat balkonlu
     * ekstra detaylı ortaçağ şatosu inşa eder.
     * Yerel koordinat: x in [-10..10], z in [-10..10], ön kapı güneyde (z = +10..-? -> z=-10 oyuncu tarafı!)
     */
    private void buildCastle(World w, int ox, int oy, int oz, List<SavedBlock> snap) {
        Random rng = new Random(42L + System.currentTimeMillis());

        // 0) Önce iç/üst alanı temizle (ağaç, çimen vb. içine girmesin)
        for (int x = -11; x <= 11; x++) {
            for (int z = -15; z <= 11; z++) {
                for (int y = 0; y <= 24; y++) {
                    setBlock(w, ox + x, oy + y, oz + z, Material.AIR, snap);
                }
            }
        }

        // 1) Sağlam taş kaide / platform (y = 0, y = 1, y = 2 -> yükseltilmiş görkemli şato)
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                setBlock(w, ox + x, oy - 1, oz + z, Material.DEEPSLATE_BRICKS, snap);
                setBlock(w, ox + x, oy, oz + z, weatheredStone(rng), snap);
                setBlock(w, ox + x, oy + 1, oz + z, weatheredStone(rng), snap);
                // Avlu zemini y = 2
                boolean path = Math.abs(x) <= 2;
                Material floor = path ? ((x == 0 && z <= 4) ? Material.RED_CARPET : Material.POLISHED_ANDESITE)
                        : ((Math.abs(x + z) % 2 == 0) ? Material.COBBLESTONE : Material.STONE_BRICKS);
                if (floor == Material.RED_CARPET) {
                    setBlock(w, ox + x, oy + 2, oz + z, Material.POLISHED_ANDESITE, snap);
                    setBlock(w, ox + x, oy + 3, oz + z, Material.RED_CARPET, snap);
                } else {
                    setBlock(w, ox + x, oy + 2, oz + z, floor, snap);
                }
            }
        }

        // 2) GÖRKEMLİ GENİŞ ÖN MERDİVEN (z = -14 .. -10, oyuncunun baktığı tarafta!)
        for (int step = 0; step < 3; step++) {
            int z = -13 + step;
            int y = oy + step;
            for (int x = -3; x <= 3; x++) {
                // Altını doldur
                for (int fy = oy - 1; fy < y; fy++) {
                    setBlock(w, ox + x, fy, oz + z, Material.DEEPSLATE_BRICKS, snap);
                }
                if (Math.abs(x) == 3) {
                    // Yan korkuluk / taş sütun
                    setBlock(w, ox + x, y, oz + z, Material.DEEPSLATE_BRICK_WALL, snap);
                    setBlock(w, ox + x, y + 1, oz + z, Material.STONE_BRICK_WALL, snap);
                    if (step == 0) {
                        setBlock(w, ox + x, y + 2, oz + z, Material.LANTERN, snap);
                    }
                } else {
                    setStair(w, ox + x, y, oz + z, Material.STONE_BRICK_STAIRS, BlockFace.SOUTH, Bisected.Half.BOTTOM, snap);
                }
            }
        }
        // Giriş sahanlığı (z = -10)
        for (int x = -2; x <= 2; x++) {
            setBlock(w, ox + x, oy + 2, oz - 10, Material.POLISHED_ANDESITE, snap);
        }

        // 3) DIŞ SURLAR (x = +-9, z = +-9, y = 3 .. 8) + YÜRÜNEBİLİR SUR ÜSTÜ + MAZGAL
        for (int i = -9; i <= 9; i++) {
            // Ön sur (kapı boşluğu x in [-2..2] hariç)
            if (Math.abs(i) > 2) {
                buildWallColumn(w, ox + i, oy, oz - 9, 8, rng, snap);
            }
            // Arka sur
            buildWallColumn(w, ox + i, oy, oz + 9, 8, rng, snap);
            // Sol ve sağ sur
            buildWallColumn(w, ox - 9, oy, oz + i, 8, rng, snap);
            buildWallColumn(w, ox + 9, oy, oz + i, 8, rng, snap);
        }

        // Yürünebilir sur yolu (y = 8) ve mazgal dişleri (y = 9..10)
        for (int i = -8; i <= 8; i++) {
            boolean tooth = (Math.abs(i) % 2 == 0);
            // Arka sur yolu
            setBlock(w, ox + i, oy + 8, oz + 8, Material.SPRUCE_PLANKS, snap);
            setBlock(w, ox + i, oy + 9, oz + 9, tooth ? Material.STONE_BRICKS : Material.STONE_BRICK_SLAB, snap);
            // Ön sur yolu
            setBlock(w, ox + i, oy + 8, oz - 8, Material.SPRUCE_PLANKS, snap);
            setBlock(w, ox + i, oy + 9, oz - 9, tooth ? Material.STONE_BRICKS : Material.STONE_BRICK_SLAB, snap);
            // Sol sur yolu
            setBlock(w, ox - 8, oy + 8, oz + i, Material.SPRUCE_PLANKS, snap);
            setBlock(w, ox - 9, oy + 9, oz + i, tooth ? Material.STONE_BRICKS : Material.STONE_BRICK_SLAB, snap);
            // Sağ sur yolu
            setBlock(w, ox + 8, oy + 8, oz + i, Material.SPRUCE_PLANKS, snap);
            setBlock(w, ox + 9, oy + 9, oz + i, tooth ? Material.STONE_BRICKS : Material.STONE_BRICK_SLAB, snap);

            // Dış cepheye fenerler
            if (Math.abs(i) == 4) {
                setBlock(w, ox + i, oy + 10, oz - 9, Material.LANTERN, snap);
                setBlock(w, ox + i, oy + 10, oz + 9, Material.LANTERN, snap);
                setBlock(w, ox - 9, oy + 10, oz + i, Material.LANTERN, snap);
                setBlock(w, ox + 9, oy + 10, oz + i, Material.LANTERN, snap);
            }
        }

        // 4) KAPI KULESİ / KEMERLİ GİRİŞ (z = -9 .. -7, x = -2 .. 2)
        for (int x = -3; x <= 3; x++) {
            for (int y = 3; y <= 10; y++) {
                if (Math.abs(x) == 3) {
                    setBlock(w, ox + x, oy + y, oz - 9, Material.DEEPSLATE_BRICKS, snap);
                    setBlock(w, ox + x, oy + y, oz - 10, y < 8 ? Material.STONE_BRICKS : Material.CHISELED_STONE_BRICKS, snap);
                }
            }
        }
        // Kemer üstü ve demir parmaklık kapı (açık yürüyüş yüksekliği!)
        for (int x = -2; x <= 2; x++) {
            setBlock(w, ox + x, oy + 8, oz - 9, Material.DEEPSLATE_BRICKS, snap);
            setBlock(w, ox + x, oy + 9, oz - 9, Material.CHISELED_STONE_BRICKS, snap);
            setBlock(w, ox + x, oy + 10, oz - 9, (Math.abs(x) % 2 == 0) ? Material.STONE_BRICKS : Material.AIR, snap);
            // Yarı kalkık portcullis (demir parmaklık)
            setBlock(w, ox + x, oy + 7, oz - 9, Material.IRON_BARS, snap);
        }
        setStair(w, ox - 2, oy + 7, oz - 10, Material.STONE_BRICK_STAIRS, BlockFace.WEST, Bisected.Half.TOP, snap);
        setStair(w, ox + 2, oy + 7, oz - 10, Material.STONE_BRICK_STAIRS, BlockFace.EAST, Bisected.Half.TOP, snap);
        setLantern(w, ox - 2, oy + 6, oz - 10, true, snap);
        setLantern(w, ox + 2, oy + 6, oz - 10, true, snap);

        // 5) AVLUDAN SUR ÜSTÜNE ÇIKAN ÇİFT AHŞAP MERDİVEN (x = -7, +7, z = -6 .. -1)
        for (int s = 0; s < 6; s++) {
            int y = oy + 3 + s;
            int z = oz - 2 - s;
            setStair(w, ox - 7, y, z, Material.SPRUCE_STAIRS, BlockFace.NORTH, Bisected.Half.BOTTOM, snap);
            setStair(w, ox + 7, y, z, Material.SPRUCE_STAIRS, BlockFace.NORTH, Bisected.Half.BOTTOM, snap);
            setBlock(w, ox - 6, y, z, Material.OAK_FENCE, snap);
            setBlock(w, ox + 6, y, z, Material.OAK_FENCE, snap);
            // Destek direkleri
            for (int fy = oy + 3; fy < y; fy++) {
                if (s % 2 == 0) {
                    setBlock(w, ox - 7, fy, z, Material.SPRUCE_FENCE, snap);
                    setBlock(w, ox + 7, fy, z, Material.SPRUCE_FENCE, snap);
                }
            }
        }

        // 6) ANA SARAY / İÇ KALE (KEEP) (x = -5..5, z = -1..7, 2 katlı + teras!)
        for (int x = -5; x <= 5; x++) {
            for (int z = -1; z <= 7; z++) {
                boolean isEdge = (Math.abs(x) == 5 || z == -1 || z == 7);
                boolean isCorner = (Math.abs(x) == 5 && (z == -1 || z == 7));
                for (int y = 3; y <= 13; y++) {
                    if (isCorner) {
                        setBlock(w, ox + x, oy + y, oz + z, Material.DEEPSLATE_BRICKS, snap);
                    } else if (isEdge) {
                        // Ön giriş kapısı (z = -1, x = -1..1, y = 3..6)
                        if (z == -1 && Math.abs(x) <= 1 && y <= 6) {
                            setBlock(w, ox + x, oy + y, oz + z, Material.AIR, snap);
                            continue;
                        }
                        // Kemerli pencereler (cam vitray + demir)
                        boolean win1 = (y >= 5 && y <= 6) && (z == 3 || Math.abs(x) == 3);
                        boolean win2 = (y >= 9 && y <= 11) && (z == 3 || Math.abs(x) == 3 || (z == -1 && x == 0));
                        if (win1 || win2) {
                            setBlock(w, ox + x, oy + y, oz + z, Material.YELLOW_STAINED_GLASS_PANE, snap);
                        } else {
                            setBlock(w, ox + x, oy + y, oz + z, weatheredStone(rng), snap);
                        }
                    }
                }
                // 2. Kat ahşap döşeme (y = 8)
                if (!isEdge) {
                    setBlock(w, ox + x, oy + 8, oz + z, Material.SPRUCE_PLANKS, snap);
                }
                // Teras / Çatı tabanı (y = 13)
                if (!isEdge) {
                    setBlock(w, ox + x, oy + 13, oz + z, Material.DEEPSLATE_TILES, snap);
                }
            }
        }

        // İç saray ön merdiveni (avlu -> salon)
        for (int x = -1; x <= 1; x++) {
            setStair(w, ox + x, oy + 3, oz - 2, Material.STONE_BRICK_STAIRS, BlockFace.SOUTH, Bisected.Half.BOTTOM, snap);
            setBlock(w, ox + x, oy + 3, oz - 1, Material.RED_CARPET, snap);
        }
        setLantern(w, ox - 2, oy + 6, oz - 2, true, snap);
        setLantern(w, ox + 2, oy + 6, oz - 2, true, snap);

        // İÇ MERDİVEN (1. kat salondan 2. kat galeriye çıkan şık merdiven!)
        for (int s = 0; s < 5; s++) {
            int y = oy + 3 + s;
            int z = oz + 1 + s;
            // Tavan boşluğunu aç ki kafa çarpmasın
            setBlock(w, ox - 4, oy + 8, z, Material.AIR, snap);
            setBlock(w, ox - 3, oy + 8, z, Material.AIR, snap);
            setStair(w, ox - 4, y, z, Material.DARK_OAK_STAIRS, BlockFace.SOUTH, Bisected.Half.BOTTOM, snap);
            setStair(w, ox - 3, y, z, Material.DARK_OAK_STAIRS, BlockFace.SOUTH, Bisected.Half.BOTTOM, snap);
            setBlock(w, ox - 2, y, z, Material.SPRUCE_FENCE, snap);
        }

        // İç mekan detayları: Avize & Kraliyet Tahtı
        setBlock(w, ox, oy + 7, oz + 3, Material.CHAIN, snap);
        setBlock(w, ox, oy + 6, oz + 3, Material.OCHRE_FROGLIGHT, snap);
        setBlock(w, ox - 1, oy + 6, oz + 3, Material.LANTERN, snap);
        setBlock(w, ox + 1, oy + 6, oz + 3, Material.LANTERN, snap);

        // Taht
        setBlock(w, ox, oy + 3, oz + 5, Material.GOLD_BLOCK, snap);
        setStair(w, ox, oy + 4, oz + 5, Material.DARK_OAK_STAIRS, BlockFace.NORTH, Bisected.Half.BOTTOM, snap);
        setBlock(w, ox - 1, oy + 3, oz + 5, Material.RED_WOOL, snap);
        setBlock(w, ox + 1, oy + 3, oz + 5, Material.RED_WOOL, snap);

        // Saray sivri kırma çatısı (y = 14 .. 18)
        for (int layer = 0; layer <= 4; layer++) {
            int y = oy + 14 + layer;
            int rx = 5 - layer;
            for (int z = -1; z <= 7; z++) {
                setStair(w, ox - rx, y, oz + z, Material.DARK_PRISMARINE_STAIRS, BlockFace.EAST, Bisected.Half.BOTTOM, snap);
                setStair(w, ox + rx, y, oz + z, Material.DARK_PRISMARINE_STAIRS, BlockFace.WEST, Bisected.Half.BOTTOM, snap);
                if (z == -1 || z == 7) {
                    for (int fx = -rx + 1; fx <= rx - 1; fx++) {
                        setBlock(w, ox + fx, y, oz + z, Material.SPRUCE_PLANKS, snap);
                    }
                }
            }
        }
        // Çatı mahyası + altın alem
        for (int z = -1; z <= 7; z++) {
            setBlock(w, ox, oy + 18, oz + z, Material.GOLD_BLOCK, snap);
        }
        setBlock(w, ox, oy + 19, oz - 1, Material.LIGHTNING_ROD, snap);
        setBlock(w, ox, oy + 19, oz + 7, Material.LIGHTNING_ROD, snap);

        // 7) 4 KÖŞE KULESİ (sivri çatılı, çıkıntılı, detaylı!)
        buildCornerTower(w, ox - 9, oy, oz - 9, rng, snap);
        buildCornerTower(w, ox + 9, oy, oz - 9, rng, snap);
        buildCornerTower(w, ox - 9, oy, oz + 9, rng, snap);
        buildCornerTower(w, ox + 9, oy, oz + 9, rng, snap);
    }

    private void buildWallColumn(World w, int x, int oy, int z, int topH, Random rng, List<SavedBlock> snap) {
        for (int y = 3; y <= topH; y++) {
            Material m = (y == 3 || y == topH) ? Material.DEEPSLATE_BRICKS : weatheredStone(rng);
            setBlock(w, x, oy + y, z, m, snap);
        }
    }

    private void buildCornerTower(World w, int cx, int oy, int cz, Random rng, List<SavedBlock> snap) {
        // 5x5 sağlam kule gövdesi (y = 0 .. 13)
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                boolean corner = (Math.abs(dx) == 2 && Math.abs(dz) == 2);
                boolean edge = (Math.abs(dx) == 2 || Math.abs(dz) == 2);
                for (int y = 0; y <= 13; y++) {
                    if (corner) {
                        if (y == 0) continue;
                        setBlock(w, cx + dx, oy + y, cz + dz, Material.DEEPSLATE_BRICKS, snap);
                    } else if (edge) {
                        // Ok mazgalları / dar pencereler
                        boolean slit = (y == 6 || y == 10) && (dx == 0 || dz == 0);
                        setBlock(w, cx + dx, oy + y, cz + dz, slit ? Material.IRON_BARS : weatheredStone(rng), snap);
                    } else {
                        setBlock(w, cx + dx, oy + y, cz + dz, (y == 2 || y == 8 || y == 13) ? Material.SPRUCE_PLANKS : Material.AIR, snap);
                    }
                }
            }
        }

        // Üst çıkıntılı siper (machicolation / y = 13..14)
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                boolean rim = (Math.abs(dx) == 3 || Math.abs(dz) == 3);
                if (rim && !(Math.abs(dx) == 3 && Math.abs(dz) == 3)) {
                    setBlock(w, cx + dx, oy + 13, cz + dz, Material.DEEPSLATE_BRICK_SLAB, snap);
                    boolean tooth = ((Math.abs(dx) + Math.abs(dz)) % 2 == 0);
                    if (tooth) {
                        setBlock(w, cx + dx, oy + 14, cz + dz, Material.STONE_BRICKS, snap);
                    }
                }
            }
        }

        // Sivri piramit/konik koyu prizmarin çatı (y = 15 .. 20)
        for (int layer = 0; layer <= 3; layer++) {
            int r = 3 - layer;
            int y = oy + 15 + layer;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean outer = (Math.abs(dx) == r || Math.abs(dz) == r);
                    if (!outer) continue;
                    BlockFace face;
                    if (Math.abs(dx) >= Math.abs(dz)) {
                        face = (dx < 0) ? BlockFace.EAST : BlockFace.WEST;
                    } else {
                        face = (dz < 0) ? BlockFace.SOUTH : BlockFace.NORTH;
                    }
                    setStair(w, cx + dx, y, cz + dz, Material.DARK_PRISMARINE_STAIRS, face, Bisected.Half.BOTTOM, snap);
                }
            }
        }
        // Çatı tepesi altın alem + fener
        setBlock(w, cx, oy + 19, cz, Material.DARK_PRISMARINE, snap);
        setBlock(w, cx, oy + 20, cz, Material.GOLD_BLOCK, snap);
        setBlock(w, cx, oy + 21, cz, Material.LIGHTNING_ROD, snap);
        setLantern(w, cx, oy + 12, cz, true, snap);
    }

    private Material weatheredStone(Random rng) {
        int r = rng.nextInt(10);
        if (r < 5) return Material.STONE_BRICKS;
        if (r < 7) return Material.CRACKED_STONE_BRICKS;
        if (r < 9) return Material.ANDESITE;
        return Material.MOSSY_STONE_BRICKS;
    }

    private void setBlock(World w, int x, int y, int z, Material mat, List<SavedBlock> snap) {
        Block b = w.getBlockAt(x, y, z);
        snap.add(new SavedBlock(w, x, y, z, b.getBlockData().clone()));
        b.setType(mat, false);
    }

    private void setStair(World w, int x, int y, int z, Material mat, BlockFace facing,
                          Bisected.Half half, List<SavedBlock> snap) {
        Block b = w.getBlockAt(x, y, z);
        snap.add(new SavedBlock(w, x, y, z, b.getBlockData().clone()));
        Stairs st = (Stairs) mat.createBlockData();
        st.setFacing(facing);
        st.setHalf(half);
        b.setBlockData(st, false);
    }

    private void setLantern(World w, int x, int y, int z, boolean hanging, List<SavedBlock> snap) {
        Block b = w.getBlockAt(x, y, z);
        snap.add(new SavedBlock(w, x, y, z, b.getBlockData().clone()));
        Lantern l = (Lantern) Material.LANTERN.createBlockData();
        l.setHanging(hanging);
        b.setBlockData(l, false);
    }
}
