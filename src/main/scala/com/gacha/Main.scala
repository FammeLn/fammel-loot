package com.gacha

import akka.actor.typed.ActorSystem
import akka.actor.typed.scaladsl.Behaviors
import akka.http.scaladsl.Http
import akka.http.scaladsl.server.Directives._
import akka.http.scaladsl.server.Route
import akka.http.scaladsl.model.HttpMethods._
import akka.http.scaladsl.model.headers._
import scala.concurrent.ExecutionContextExecutor
import scala.io.StdIn
import com.typesafe.config.ConfigFactory
import com.gacha.models._
import com.gacha.services.{GachaService, UserService, EmailService}
import com.gacha.routes.GachaRoutes
import java.time.LocalDateTime

object Main {
  
  def main(args: Array[String]): Unit = {
    implicit val system: ActorSystem[Nothing] = ActorSystem(Behaviors.empty, "gacha-system")
    implicit val executionContext: ExecutionContextExecutor = system.executionContext
    
    val config = ConfigFactory.load()
    val host = config.getString("http.host")
    val port = config.getInt("http.port")
    
    // Инициализация тестовых данных
    val itemPool = createTestItemPool()
    
    // Создание сервисов
    val emailService = new EmailService()
    val gachaService = GachaService(itemPool)
    val userService = new UserService(emailService)
    
    // Создание маршрутов
    val gachaRoutes = new GachaRoutes(gachaService, userService, itemPool)
    
    // CORS поддержка
    val corsHeaders = List(
      `Access-Control-Allow-Origin`.*,
      `Access-Control-Allow-Methods`(GET, POST, PUT, DELETE, OPTIONS),
      `Access-Control-Allow-Headers`("Content-Type", "Authorization", "X-User-Id"),
      `Access-Control-Max-Age`(86400)
    )
    
    def addCorsHeaders(route: Route): Route = {
      respondWithHeaders(corsHeaders) {
        route
      }
    }
    
    // Полный маршрут с CORS и health check
    val routes = addCorsHeaders {
      options {
        complete("")
      } ~
      pathPrefix("health") {
        get {
          complete("OK")
        }
      } ~ 
      gachaRoutes.routes ~
      // Serve static files (frontend)
      pathSingleSlash {
        getFromFile("/app/frontend/index.html")
      } ~
      getFromDirectory("/app/frontend")
    }
    
    // Запуск сервера
    val bindingFuture = Http().newServerAt(host, port).bind(routes)
    
    println(s"""
      |╔═══════════════════════════════════════════════╗
      |║   Gacha Simulator Server Started!            ║
      |║   http://$host:$port                     ║
      |║                                               ║
      |║   Endpoints:                                  ║
      |║   - GET  /health                              ║
      |║   - POST /api/users/create                    ║
      |║   - GET  /api/users/{id}                      ║
      |║   - POST /api/gacha/pull                      ║
      |║   - GET  /api/gacha/items                     ║
      |║   - GET  /api/gacha/simulate/{count}          ║
      |║   - GET  /api/collection/{userId}             ║
      |║   - GET  /api/stats/{userId}                  ║
      |║                                               ║
      |║   Server is running. Ctrl+C to stop.          ║
      |╚═══════════════════════════════════════════════╝
    """.stripMargin)
    
    // Держим сервер запущенным
    scala.concurrent.Await.result(bindingFuture, scala.concurrent.duration.Duration.Inf)
    scala.concurrent.Await.result(system.whenTerminated, scala.concurrent.duration.Duration.Inf)
  }
  
  /**
   * Создает тестовый пул предметов
   */
  private def createTestItemPool(): List[Item] = {
    List(
      // LEGENDARY
      Item(1, "Dragon Slayer Sword", "Legendary weapon forged in dragon fire", Rarity.LEGENDARY, ItemType.WEAPON, "/images/weapons/dragon_slayer.png"),
      Item(2, "Phoenix Feather", "Rare artifact of resurrection", Rarity.LEGENDARY, ItemType.ARTIFACT, "/images/artifacts/phoenix_feather.png"),
      Item(3, "Celestial Knight", "Elite warrior from the heavens", Rarity.LEGENDARY, ItemType.CHARACTER, "/images/characters/celestial_knight.png"),
      
      // EPIC
      Item(4, "Thunder Blade", "Sword infused with lightning", Rarity.EPIC, ItemType.WEAPON, "/images/weapons/thunder_blade.png"),
      Item(5, "Shadow Cloak", "Grants stealth abilities", Rarity.EPIC, ItemType.ARTIFACT, "/images/artifacts/shadow_cloak.png"),
      Item(6, "Fire Mage", "Master of flame magic", Rarity.EPIC, ItemType.CHARACTER, "/images/characters/fire_mage.png"),
      Item(7, "Ice Shield", "Defensive artifact of ice", Rarity.EPIC, ItemType.ARTIFACT, "/images/artifacts/ice_shield.png"),
      
      // RARE
      Item(8, "Steel Sword", "Reliable weapon for warriors", Rarity.RARE, ItemType.WEAPON, "/images/weapons/steel_sword.png"),
      Item(9, "Healing Potion", "Restores health", Rarity.RARE, ItemType.CONSUMABLE, "/images/consumables/healing_potion.png"),
      Item(10, "Forest Ranger", "Skilled archer", Rarity.RARE, ItemType.CHARACTER, "/images/characters/forest_ranger.png"),
      Item(11, "Lucky Charm", "Increases drop rates", Rarity.RARE, ItemType.ARTIFACT, "/images/artifacts/lucky_charm.png"),
      
      // COMMON
      Item(12, "Wooden Sword", "Basic training weapon", Rarity.COMMON, ItemType.WEAPON, "/images/weapons/wooden_sword.png"),
      Item(13, "Leather Armor", "Basic protection", Rarity.COMMON, ItemType.ARMOR, "/images/armor/leather_armor.png"),
      Item(14, "Novice Adventurer", "Starting character", Rarity.COMMON, ItemType.CHARACTER, "/images/characters/novice.png"),
      Item(15, "Bread", "Simple food item", Rarity.COMMON, ItemType.CONSUMABLE, "/images/consumables/bread.png"),
      Item(16, "Health Potion", "Small healing effect", Rarity.COMMON, ItemType.CONSUMABLE, "/images/consumables/health_potion.png")
    )
  }
}
