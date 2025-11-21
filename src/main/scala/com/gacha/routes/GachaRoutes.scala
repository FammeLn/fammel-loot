package com.gacha.routes

import akka.http.scaladsl.server.Directives._
import akka.http.scaladsl.server.Route
import akka.http.scaladsl.model.StatusCodes
import de.heikoseeberger.akkahttpcirce.FailFastCirceSupport._
import io.circe.generic.auto._
import io.circe.syntax._
import io.circe.{Encoder, Json}
import scala.concurrent.{ExecutionContext, Future}
import com.gacha.models._
import com.gacha.services.{GachaService, UserService}
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object JsonEncoders {
  implicit val localDateTimeEncoder: Encoder[LocalDateTime] = 
    Encoder.encodeString.contramap[LocalDateTime](_.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
  
  implicit val rarityEncoder: Encoder[Rarity.Rarity] = 
    Encoder.encodeString.contramap[Rarity.Rarity](_.toString)
    
  implicit val userRoleEncoder: Encoder[UserRole.UserRole] = 
    Encoder.encodeString.contramap[UserRole.UserRole](_.toString)
    
  implicit val itemTypeEncoder: Encoder[ItemType.ItemType] = 
    Encoder.encodeString.contramap[ItemType.ItemType](_.toString)
}

/**
 * REST API маршруты для gacha системы
 */
class GachaRoutes(
  gachaService: GachaService,
  userService: UserService,
  itemPool: List[Item]
)(implicit ec: ExecutionContext) {
  
  import JsonEncoders._
  import akka.http.scaladsl.model.HttpMethods._
  import akka.http.scaladsl.model.headers._
  
  val routes: Route = {
    pathPrefix("api") {
      userRoutes ~ adminRoutes ~ gachaRoutes ~ collectionRoutes ~ statsRoutes ~ gameRoutes
    }
  }
  
  /**
   * Маршруты для администратора
   */
  private def adminRoutes: Route = pathPrefix("admin") {
    // Middleware для проверки прав админа (упрощенно через заголовок X-User-Id)
    headerValueByName("X-User-Id") { adminIdStr =>
      val adminId = adminIdStr.toLong
      onSuccess(userService.getUser(adminId)) {
        case Some(admin) if admin.role == UserRole.ADMIN =>
          // GET /api/admin/users - список всех пользователей
          path("users") {
            get {
              onSuccess(userService.getAllUsers()) { users =>
                complete(users.map(u => UserResponse(
                  id = u.id,
                  username = u.username,
                  email = u.email,
                  role = u.role.toString,
                  currency = u.currency
                )))
              }
            }
          } ~
          // POST /api/admin/users/{id}/role - изменить роль
          path("users" / LongNumber / "role") { targetUserId =>
            post {
              entity(as[UpdateRoleRequest]) { request =>
                val newRole = if (request.role == "ADMIN") UserRole.ADMIN else UserRole.USER
                onSuccess(userService.updateUserRole(targetUserId, newRole)) { success =>
                  if (success) complete(StatusCodes.OK, Json.obj("status" -> Json.fromString("updated")))
                  else complete(StatusCodes.NotFound, ErrorResponse("not_found", "User not found"))
                }
              }
            }
          } ~
          // POST /api/admin/users/{id}/currency - добавить валюту любому пользователю
          path("users" / LongNumber / "currency") { targetUserId =>
            post {
              entity(as[AddCurrencyRequest]) { request =>
                onSuccess(userService.addCurrency(targetUserId, request.amount)) { newBalance =>
                  complete(Json.obj("currency" -> Json.fromLong(newBalance)))
                }
              }
            }
          } ~
          // POST /api/admin/users/{id}/currency/set - установить валюту
          path("users" / LongNumber / "currency" / "set") { targetUserId =>
            post {
              entity(as[SetCurrencyRequest]) { request =>
                onSuccess(userService.setUserCurrency(targetUserId, request.amount)) { newBalance =>
                  complete(Json.obj("currency" -> Json.fromLong(newBalance)))
                }
              }
            }
          } ~
          // POST /api/admin/users/{id}/inventory - изменить инвентарь
          path("users" / LongNumber / "inventory") { targetUserId =>
            post {
              entity(as[UpdateInventoryRequest]) { request =>
                onSuccess(userService.updateInventory(targetUserId, request.itemId, request.quantity)) { success =>
                  complete(Json.obj("status" -> Json.fromString("updated")))
                }
              }
            }
          }
        case _ => complete(StatusCodes.Forbidden, ErrorResponse("forbidden", "Admin access required"))
      }
    }
  }

  /**
   * Маршруты для работы с пользователями
   */
  private def userRoutes: Route = pathPrefix("users") {
    // POST /api/users/register - начать регистрацию
    path("register") {
      post {
        entity(as[CreateUserRequest]) { request =>
          onSuccess(userService.initiateRegistration(request.username, request.email, request.password)) { message =>
            complete(StatusCodes.OK, Json.obj("message" -> Json.fromString(message)))
          }
        }
      }
    } ~
    // POST /api/users/verify - подтвердить email
    path("verify") {
      post {
        entity(as[VerifyEmailRequest]) { request =>
          onSuccess(userService.verifyEmail(request.email, request.code)) { user =>
            complete(StatusCodes.Created, UserResponse(
              id = user.id,
              username = user.username,
              email = user.email,
              role = user.role.toString,
              currency = user.currency
            ))
          }
        }
      }
    } ~
    // POST /api/users/create - создать пользователя (Legacy, теперь вызывает initiateRegistration)
    path("create") {
      post {
        entity(as[CreateUserRequest]) { request =>
          // Для совместимости со старым фронтендом, если он еще не обновлен,
          // мы можем либо вернуть ошибку, либо (для теста) создать сразу.
          // Но по требованию "люди регистрировались с подтвержденных имейлов",
          // мы должны заставить их использовать verify.
          // Поэтому перенаправляем на логику регистрации.
          onSuccess(userService.initiateRegistration(request.username, request.email, request.password)) { message =>
             complete(StatusCodes.Accepted, Json.obj(
               "message" -> Json.fromString("Verification code sent. Please verify at /api/users/verify"),
               "action" -> Json.fromString("verify_required")
             ))
          }
        }
      }
    } ~
    // POST /api/users/login - вход
    path("login") {
      post {
        entity(as[LoginRequest]) { request =>
          onSuccess(userService.login(request.username, request.password)) { user =>
            complete(StatusCodes.OK, UserResponse(
              id = user.id,
              username = user.username,
              email = user.email,
              role = user.role.toString,
              currency = user.currency
            ))
          }
        }
      }
    } ~
    // GET /api/users/{id} - получить пользователя
    path(LongNumber) { userId =>
      get {
        onSuccess(userService.getUser(userId)) {
          case Some(user) => complete(UserResponse(
            id = user.id,
            username = user.username,
            email = user.email,
            role = user.role.toString,
            currency = user.currency
          ))
          case None => complete(StatusCodes.NotFound, 
            ErrorResponse("not_found", s"User $userId not found"))
        }
      }
    } ~
    // POST /api/users/{id}/currency/add - добавить валюту (ADMIN ONLY)
    path(LongNumber / "currency" / "add") { userId =>
      post {
        entity(as[AddCurrencyRequest]) { request =>
          onSuccess(userService.getUser(userId)) {
            case Some(user) if user.role == UserRole.ADMIN =>
              onSuccess(userService.addCurrency(userId, request.amount)) { newBalance =>
                complete(Json.obj("currency" -> Json.fromLong(newBalance)))
              }
            case Some(_) => complete(StatusCodes.Forbidden, ErrorResponse("forbidden", "Only admins can add currency manually"))
            case None => complete(StatusCodes.NotFound, ErrorResponse("not_found", "User not found"))
          }
        }
      }
    }
  }

  /**
   * Маршруты для игр
   */
  private def gameRoutes: Route = pathPrefix("games") {
    // POST /api/games/flappy/reward - награда за Flappy Bird
    path("flappy" / "reward") {
      post {
        entity(as[GameRewardRequest]) { request =>
          // Простая логика: 1 очко = 10 алмазов
          // В реальном приложении нужно валидировать, что это не чит
          val reward = request.score * 10
          // Получаем ID пользователя из заголовка (в реальном app из токена)
          headerValueByName("X-User-Id") { userIdStr =>
            val userId = userIdStr.toLong
            onSuccess(userService.addCurrency(userId, reward)) { newBalance =>
              complete(Json.obj(
                "reward" -> Json.fromInt(reward),
                "currency" -> Json.fromLong(newBalance)
              ))
            }
          }
        }
      }
    }
  }
  
  /**
   * Маршруты для gacha pulls
   */
  private def gachaRoutes: Route = pathPrefix("gacha") {
    // POST /api/gacha/pull - выполнить pull
    path("pull") {
      post {
        entity(as[PullRequest]) { request =>
          val pullFuture = for {
            userOpt <- userService.getUser(request.userId)
            user = userOpt.getOrElse(throw new Exception(s"User ${request.userId} not found"))
            
            // Проверка валюты
            cost = gachaService.calculateCost(request.count)
            _ = if (user.currency < cost) throw new Exception("Insufficient currency")
            
            // Получение текущего pity счетчика
            currentPity <- userService.getCurrentPityCounter(request.userId)
            
            // Выполнение pulls
            (items, newPity) = gachaService.performMultiplePulls(request.count, currentPity)
            
            // Обновление валюты
            newCurrency = user.currency - cost
            _ <- userService.updateUserCurrency(request.userId, newCurrency)
            
            // Создание результатов с проверкой новых предметов
            results <- Future.sequence(items.map { item =>
              for {
                isNew <- userService.addToCollection(request.userId, item.id)
                _ <- userService.addPullHistory(
                  request.userId, 
                  item.id, 
                  item.rarity, 
                  request.bannerType, 
                  newPity
                )
              } yield PullResult(item, isNew, newPity)
            })
            
          } yield PullResponse(results, newCurrency, newPity)
          
          onSuccess(pullFuture) { response =>
            complete(StatusCodes.OK, response)
          }
        }
      }
    } ~
    // GET /api/gacha/items - получить все доступные предметы
    path("items") {
      get {
        complete(itemPool)
      }
    } ~
    // GET /api/gacha/simulate/{count} - симуляция pulls
    path("simulate" / IntNumber) { count =>
      get {
        val simulation = gachaService.simulatePulls(count)
        val results = simulation.map { case (rarity, cnt) => 
          Json.obj("rarity" -> Json.fromString(rarity.toString), "count" -> Json.fromInt(cnt))
        }.toList
        complete(results)
      }
    }
  }
  
  /**
   * Маршруты для коллекции
   */
  private def collectionRoutes: Route = pathPrefix("collection") {
    // GET /api/collection/{userId} - получить коллекцию пользователя
    path(LongNumber) { userId =>
      get {
        val collectionFuture = for {
          collections <- userService.getUserCollection(userId)
          items = collections.map { uc =>
            val item = itemPool.find(_.id == uc.itemId).get
            CollectionItem(item, uc.quantity, uc.firstObtainedAt.toString)
          }
        } yield CollectionResponse(items)
        
        onSuccess(collectionFuture) { response =>
          complete(response)
        }
      }
    }
  }
  
  /**
   * Маршруты для статистики
   */
  private def statsRoutes: Route = pathPrefix("stats") {
    // GET /api/stats/{userId} - получить статистику пользователя
    path(LongNumber) { userId =>
      get {
        val statsFuture = for {
          stats <- userService.calculateUserStats(userId)
          history <- userService.getUserPullHistory(userId, 20)
        } yield StatsResponse(stats, history)
        
        onSuccess(statsFuture) { response =>
          complete(response)
        }
      }
    }
  }
}
