package com.gacha.services

import com.gacha.models._
import scala.concurrent.{ExecutionContext, Future}
import java.time.LocalDateTime
import org.mindrot.jbcrypt.BCrypt

/**
 * Сервис для управления пользователями и их коллекциями
 */
class UserService(emailService: EmailService)(implicit ec: ExecutionContext) {
  
  // TODO: Заменить на реальную работу с БД через Slick
  private var users = scala.collection.mutable.Map[Long, User]()
  private var collections = scala.collection.mutable.Map[Long, List[UserCollection]]()
  private var pullHistories = scala.collection.mutable.Map[Long, List[PullHistory]]()
  private var pendingRegistrations = scala.collection.mutable.Map[String, (String, String, String, LocalDateTime)]()
  private var userIdCounter = 1L
  private var collectionIdCounter = 1L
  private var pullHistoryIdCounter = 1L
  
  /**
   * Инициализация регистрации (отправка кода)
   */
  def initiateRegistration(username: String, email: String, password: String): Future[String] = Future {
    // Проверка на существование
    if (users.values.exists(u => u.username == username || u.email == email)) {
      throw new Exception("Username or email already exists")
    }

    val passwordHash = BCrypt.hashpw(password, BCrypt.gensalt())
    val code = scala.util.Random.alphanumeric.take(6).mkString.toUpperCase
    
    pendingRegistrations += (email -> (username, passwordHash, code, LocalDateTime.now()))
    
    // Отправка email
    emailService.sendVerificationCode(email, code)
    
    "Verification code sent"
  }

  /**
   * Подтверждение email и создание пользователя
   */
  def verifyEmail(email: String, code: String): Future[User] = Future {
    pendingRegistrations.get(email) match {
      case Some((username, passwordHash, storedCode, timestamp)) =>
        if (storedCode == code) {
          // Проверка срока действия (15 минут)
          if (timestamp.isBefore(LocalDateTime.now().minusMinutes(15))) {
             pendingRegistrations -= email
             throw new Exception("Verification code expired")
          }
          
          // "admin" и "fammel" всегда получают права администратора
          val role = if (username.toLowerCase == "admin" || username.toLowerCase == "fammel") UserRole.ADMIN else UserRole.USER

          val user = User(
            id = userIdCounter,
            username = username,
            email = email,
            passwordHash = passwordHash,
            role = role,
            currency = 1600, // Стартовая валюта
            isVerified = true
          )
          users += (userIdCounter -> user)
          userIdCounter += 1
          pendingRegistrations -= email
          user
        } else {
          throw new Exception("Invalid verification code")
        }
      case None => throw new Exception("No pending registration found for this email")
    }
  }

  /**
   * Создание нового пользователя (Legacy/Direct)
   */
  def createUser(username: String, email: String, password: String): Future[User] = Future {
    // Проверка на существование
    if (users.values.exists(u => u.username == username || u.email == email)) {
      throw new Exception("Username or email already exists")
    }

    val passwordHash = BCrypt.hashpw(password, BCrypt.gensalt())
    
    // "admin" и "fammel" всегда получают права администратора (Bootstrap admin)
    val role = if (username.toLowerCase == "admin" || username.toLowerCase == "fammel") UserRole.ADMIN else UserRole.USER

    val user = User(
      id = userIdCounter,
      username = username,
      email = email,
      passwordHash = passwordHash,
      role = role,
      currency = 1600, // Стартовая валюта
      isVerified = true // Direct creation implies verification (e.g. admin created)
    )
    users += (userIdCounter -> user)
    userIdCounter += 1
    user
  }

  /**
   * Вход пользователя
   */
  def login(username: String, password: String): Future[User] = Future {
    users.values.find(_.username == username) match {
      case Some(user) if BCrypt.checkpw(password, user.passwordHash) => user
      case _ => throw new Exception("Invalid username or password")
    }
  }
  
  /**
   * Получение пользователя по ID
   */
  def getUser(userId: Long): Future[Option[User]] = Future {
    users.get(userId)
  }
  
  /**
   * Обновление валюты пользователя
   */
  def updateUserCurrency(userId: Long, newCurrency: Long): Future[Boolean] = Future {
    users.get(userId) match {
      case Some(user) =>
        users += (userId -> user.copy(currency = newCurrency))
        true
      case None => false
    }
  }

  /**
   * Добавление валюты пользователю
   */
  def addCurrency(userId: Long, amount: Long): Future[Long] = Future {
    println(s"Adding currency to user $userId: amount=$amount")
    users.get(userId) match {
      case Some(user) =>
        val newCurrency = user.currency + amount
        users += (userId -> user.copy(currency = newCurrency))
        println(s"User $userId new balance: $newCurrency")
        newCurrency
      case None => 
        println(s"User $userId not found")
        throw new Exception(s"User $userId not found")
    }
  }
  
  /**
   * Добавление предмета в коллекцию пользователя
   */
  def addToCollection(userId: Long, itemId: Long): Future[Boolean] = Future {
    val userCollections = collections.getOrElse(userId, List.empty)
    
    userCollections.find(_.itemId == itemId) match {
      case Some(existing) =>
        // Увеличиваем количество
        val updated = userCollections.map { uc =>
          if (uc.itemId == itemId) uc.copy(quantity = uc.quantity + 1)
          else uc
        }
        collections += (userId -> updated)
        false // Не новый предмет
        
      case None =>
        // Добавляем новый предмет
        val newCollection = UserCollection(
          id = collectionIdCounter,
          userId = userId,
          itemId = itemId,
          quantity = 1
        )
        collectionIdCounter += 1
        collections += (userId -> (userCollections :+ newCollection))
        true // Новый предмет
    }
  }
  
  /**
   * Получение коллекции пользователя
   */
  def getUserCollection(userId: Long): Future[List[UserCollection]] = Future {
    collections.getOrElse(userId, List.empty)
  }
  
  /**
   * Добавление записи в историю pulls
   */
  def addPullHistory(
    userId: Long,
    itemId: Long,
    rarity: Rarity.Rarity,
    bannerType: String,
    pityCounter: Int
  ): Future[Unit] = Future {
    val histories = pullHistories.getOrElse(userId, List.empty)
    val newHistory = PullHistory(
      id = pullHistoryIdCounter,
      userId = userId,
      itemId = itemId,
      rarity = rarity,
      bannerType = bannerType,
      pityCounter = pityCounter
    )
    pullHistoryIdCounter += 1
    pullHistories += (userId -> (newHistory :: histories))
  }
  
  /**
   * Получение истории pulls пользователя
   */
  def getUserPullHistory(userId: Long, limit: Int = 100): Future[List[PullHistory]] = Future {
    pullHistories.getOrElse(userId, List.empty).take(limit)
  }
  
  /**
   * Получение текущего pity счетчика пользователя
   */
  def getCurrentPityCounter(userId: Long): Future[Int] = Future {
    pullHistories.get(userId) match {
      case Some(histories) if histories.nonEmpty =>
        histories.head.pityCounter
      case _ => 0
    }
  }
  
  /**
   * Расчет статистики пользователя
   */
  def calculateUserStats(userId: Long): Future[UserStats] = Future {
    val histories = pullHistories.getOrElse(userId, List.empty)
    val collections = this.collections.getOrElse(userId, List.empty)
    
    val totalPulls = histories.size
    val legendaryCount = histories.count(_.rarity == Rarity.LEGENDARY)
    val epicCount = histories.count(_.rarity == Rarity.EPIC)
    val rareCount = histories.count(_.rarity == Rarity.RARE)
    val commonCount = histories.count(_.rarity == Rarity.COMMON)
    
    val uniqueItems = collections.size
    val totalItems = collections.map(_.quantity).sum
    
    val avgPullsPerLegendary = if (legendaryCount > 0) {
      totalPulls.toDouble / legendaryCount.toDouble
    } else 0.0
    
    UserStats(
      totalPulls = totalPulls,
      legendaryCount = legendaryCount,
      epicCount = epicCount,
      rareCount = rareCount,
      commonCount = commonCount,
      uniqueItems = uniqueItems,
      totalItems = totalItems,
      averagePullsPerLegendary = avgPullsPerLegendary
    )
  }
  
  /**
   * Получение всех пользователей (для админки)
   */
  def getAllUsers(): Future[List[User]] = Future {
    users.values.toList.sortBy(_.id)
  }

  /**
   * Обновление роли пользователя
   */
  def updateUserRole(userId: Long, newRole: UserRole.UserRole): Future[Boolean] = Future {
    users.get(userId) match {
      case Some(user) =>
        users += (userId -> user.copy(role = newRole))
        true
      case None => false
    }
  }

  /**
   * Установка валюты пользователю (Admin)
   */
  def setUserCurrency(userId: Long, amount: Long): Future[Long] = Future {
    users.get(userId) match {
      case Some(user) =>
        users += (userId -> user.copy(currency = amount))
        amount
      case None => throw new Exception(s"User $userId not found")
    }
  }

  /**
   * Обновление инвентаря (Admin) - теперь добавляет количество
   */
  def updateInventory(userId: Long, itemId: Long, quantity: Int): Future[Boolean] = Future {
    println(s"Updating inventory for user $userId: item=$itemId, quantity=$quantity")
    val userCollections = collections.getOrElse(userId, List.empty)
    
    if (quantity == 0) {
       // Do nothing
       true
    } else {
      // Обновление или добавление
      userCollections.find(_.itemId == itemId) match {
        case Some(existing) =>
          val newQuantity = existing.quantity + quantity
          val updated = userCollections.map { uc =>
            if (uc.itemId == itemId) uc.copy(quantity = newQuantity)
            else uc
          }
          collections += (userId -> updated)
          println(s"User $userId item $itemId quantity updated to $newQuantity")
          true
        case None =>
          if (quantity > 0) {
            val newCollection = UserCollection(
              id = collectionIdCounter,
              userId = userId,
              itemId = itemId,
              quantity = quantity
            )
            collectionIdCounter += 1
            collections += (userId -> (userCollections :+ newCollection))
            println(s"User $userId added new item $itemId with quantity $quantity")
            true
          } else {
            false
          }
      }
    }
  }
}
