package com.redhot.opmobs;

import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public class Main extends JavaPlugin implements Listener {

    // Probabilidad de convertir un mob natural en especial.
    private static final double SPECIAL_SPAWN_CHANCE = 0.20; // 1%

    // Tipos de mobs especiales.
    private NamespacedKey pokemonKey;
    private NamespacedKey bossKey;
    private NamespacedKey jackKey;

    @Override
    public void onEnable() {

        pokemonKey = new NamespacedKey(this, "pokemon");
        bossKey = new NamespacedKey(this, "boss");
        jackKey = new NamespacedKey(this, "jack");

        getServer().getPluginManager().registerEvents(this, this);

        getLogger().info("OPMobs activado correctamente.");
    }

    /*
     * DETECCIÓN DE SPAWN
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {

        LivingEntity entity = event.getEntity();

        // Solo procesamos mobs vivos.
        if (entity.isDead()) {
            return;
        }
        if(entity.getType()==EntityType.BAT){
            //Para murcielagos no pq aparecen en cavernas
            return;
        }

        Bukkit.broadcastMessage(event.getEntityType().toString());

        // Primero verificamos si es un mob generado por un plugin.
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) {

            // Esperamos 2 ticks para que otros plugins puedan agregar sus datos.
            new BukkitRunnable() {
                @Override
                public void run() {

                    if (!entity.isValid() || entity.isDead()) {
                        return;
                    }

                    processSpecialMob(entity);
                }
            }.runTaskLater(this, 2L);

            return;
        }

        // Solo los mobs naturales participan en el sorteo.
        if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.NATURAL) {
            return;
        }

        // Sorteo de probabilidad.
        if (ThreadLocalRandom.current().nextDouble() >= SPECIAL_SPAWN_CHANCE) {
            return;
        }

//        // Sorteo de probabilidad.
//        if (ThreadLocalRandom.current().nextDouble() >= SPECIAL_SPAWN_CHANCE) {
//            return;
//        }
        // Elegimos aleatoriamente el tipo especial.
        SpecialType type = getRandomSpecialType();

        // Marcamos inmediatamente.
        //markSpecialMob(entity, type);
        String comando = "opmobs pokemon "
                + event.getEntity().getWorld().getName() + " "
                + event.getEntity().getLocation().getBlockX() + " "
                + event.getEntity().getLocation().getBlockY() + " "
                + event.getEntity().getLocation().getBlockZ();

        Bukkit.broadcastMessage(comando);
        Bukkit.dispatchCommand(Bukkit.getConsoleSender(), comando);
        Bukkit.broadcastMessage("mob natural->custom en " + event.getLocation().toString());

    }

    /*
     * SELECCIÓN ALEATORIA DEL TIPO ESPECIAL
     */
    private SpecialType getRandomSpecialType() {

        int random = ThreadLocalRandom.current().nextInt(3);

        return switch (random) {
            case 0 ->
                SpecialType.POKEMON;
            case 1 ->
                SpecialType.BOSS;
            default ->
                SpecialType.JACK;
        };
    }

    /*
     * PROCESAMIENTO DE MOBS ESPECIALES
     */
    private void processSpecialMob(LivingEntity entity) {

        PersistentDataContainer data = entity.getPersistentDataContainer();

        if (data.has(pokemonKey, PersistentDataType.BYTE)) {
            applySpecialModifications(entity, SpecialType.POKEMON);
            return;
        }

        if (data.has(bossKey, PersistentDataType.BYTE)) {
            applySpecialModifications(entity, SpecialType.BOSS);
            return;
        }

        if (data.has(jackKey, PersistentDataType.BYTE)) {
            applySpecialModifications(entity, SpecialType.JACK);
        }
    }

    /*
     * MARCAR ENTIDAD COMO ESPECIAL
     */
    private void markSpecialMob(LivingEntity entity, SpecialType type) {

        PersistentDataContainer data = entity.getPersistentDataContainer();

        switch (type) {

            case POKEMON ->
                data.set(pokemonKey, PersistentDataType.BYTE, (byte) 1);

            case BOSS ->
                data.set(bossKey, PersistentDataType.BYTE, (byte) 1);

            case JACK ->
                data.set(jackKey, PersistentDataType.BYTE, (byte) 1);
        }
    }

    /*
     * MODIFICACIONES DE LOS MOBS ESPECIALES
     */
    private void applySpecialModifications(LivingEntity entity, SpecialType type) {

        entity.setGlowing(true);

        switch (type) {

            case POKEMON ->
                entity.setCustomName("§bPokemon");

            case BOSS ->
                entity.setCustomName("§cBoss");

            case JACK ->
                entity.setCustomName("§6Jack");
        }

        entity.setCustomNameVisible(true);
    }

    /*
     * COMANDOS
     */
    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {

        if (!command.getName().equalsIgnoreCase("opmobs")) {
            return false;
        }

        if (args.length != 1 && args.length != 5) {
            sender.sendMessage("§cUso:");
            sender.sendMessage("§e/opmobs <pokemon|boss|jack>");
            sender.sendMessage("§e/opmobs <pokemon|boss|jack> <mundo> <x> <y> <z>");
            return true;
        }

        SpecialType type;

        switch (args[0].toLowerCase()) {
            case "pokemon" ->
                type = SpecialType.POKEMON;
            case "boss" ->
                type = SpecialType.BOSS;
            case "jack" ->
                type = SpecialType.JACK;
            default -> {
                sender.sendMessage("§cTipo desconocido: " + args[0]);
                return true;
            }
        }

        // Sin coordenadas: solamente jugadores.
        if (args.length == 1) {

            if (!(sender instanceof org.bukkit.entity.Player player)) {
                sender.sendMessage("§cLa consola debe especificar mundo y coordenadas.");
                return true;
            }

            return spawnCommandMob(
                    sender,
                    type,
                    player.getWorld(),
                    player.getLocation()
            );
        }

        // Con coordenadas: jugadores o consola.
        World world = Bukkit.getWorld(args[1]);

        if (world == null) {
            sender.sendMessage("§cEl mundo no existe o no está cargado.");
            return true;
        }

        try {

            double x = Double.parseDouble(args[2]);
            double y = Double.parseDouble(args[3]);
            double z = Double.parseDouble(args[4]);

            Location location = new Location(world, x, y, z);

            return spawnCommandMob(sender, type, world, location);

        } catch (NumberFormatException e) {

            sender.sendMessage("§cCoordenadas inválidas.");
            return true;
        }
    }

    /*
     * GENERACIÓN MANUAL DE MOBS
     */
    private boolean spawnCommandMob(
            CommandSender sender,
            SpecialType type,
            World world,
            Location location
    ) {

        // Generamos el zombie.
        LivingEntity entity = world.spawn(
                location,
                org.bukkit.entity.Zombie.class
        );

        // Asignamos la marca.
        markSpecialMob(entity, type);

        sender.sendMessage("§aMob generado: §e" + type.name().toLowerCase());

        return true;
    }

    /*
     * TIPOS ESPECIALES
     */
    private enum SpecialType {
        POKEMON,
        BOSS,
        JACK
    }
}
